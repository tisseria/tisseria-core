package com.tisseria.iam.application.workflow

import com.tisseria.iam.domain.api.ProductRoleApi
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.AccessContextInvalidated
import com.tisseria.iam.domain.model.CatalogSnapshot
import com.tisseria.iam.domain.model.MembershipState
import com.tisseria.iam.domain.model.ProductRole
import com.tisseria.iam.domain.model.RolePermission
import com.tisseria.iam.domain.model.UserTokenClaims
import com.tisseria.iam.domain.spi.AccessInvalidationOutboxSpi
import com.tisseria.iam.domain.spi.CatalogSnapshotSpi
import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi
import com.tisseria.iam.domain.spi.InvalidationIdGeneratorSpi
import com.tisseria.iam.domain.spi.MachineClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MembershipRepositorySpi
import com.tisseria.iam.domain.spi.MembershipUnitOfWorkSpi
import com.tisseria.iam.domain.spi.ProductIdentityMappingSpi
import com.tisseria.iam.domain.spi.RoleRepositorySpi
import java.time.Clock
import org.slf4j.LoggerFactory

class ProductRoleService(
  private val humanClients: HumanClientProductRegistrySpi,
  private val machineClients: MachineClientProductRegistrySpi,
  private val identities: ProductIdentityMappingSpi,
  private val roles: RoleRepositorySpi,
  private val memberships: MembershipRepositorySpi,
  private val catalog: CatalogSnapshotSpi,
  private val unitOfWork: MembershipUnitOfWorkSpi,
  private val invalidations: AccessInvalidationOutboxSpi,
  private val invalidationIds: InvalidationIdGeneratorSpi,
  private val clock: Clock,
) : ProductRoleApi {

  override fun list(caller: UserTokenClaims): List<ProductRole> {
    val productId = resolveProduct(caller)
    return roles.list(productId)
  }

  override fun get(caller: UserTokenClaims, roleCode: String): ProductRole {
    val productId = resolveProduct(caller)
    return roles.find(productId, requireText(roleCode, "roleCode"))
      ?: throw IamException(IamErrorCode.ROLE_NOT_FOUND, "Role was not found")
  }

  override fun create(
    caller: UserTokenClaims,
    code: String,
    name: String,
    description: String,
    permissions: List<String>,
  ): ProductRole {
    val productId = resolveProduct(caller)
    val roleCode = requireText(code, "code")
    val roleName = requireText(name, "name")
    val existing = roles.list(productId)
    if (existing.any { it.code == roleCode || it.name == roleName }) {
      throw IamException(IamErrorCode.ROLE_CONFLICT, "A role with this code or name already exists")
    }
    val snapshot = currentCatalog(productId)
    val role =
      ProductRole(
        productId = productId,
        code = roleCode,
        name = roleName,
        description = description,
        permissions = copyPermissions(snapshot, permissions),
        catalogVersion = snapshot.version,
      ).normalized()
    roles.save(role)
    log.info("iam.role.created product={} role={}", role.productId, role.code)
    return role
  }

  override fun replace(
    caller: UserTokenClaims,
    roleCode: String,
    name: String,
    description: String,
    permissions: List<String>,
  ): ProductRole {
    val productId = resolveProduct(caller)
    val code = requireText(roleCode, "roleCode")
    val current =
      roles.find(productId, code)
        ?: throw IamException(IamErrorCode.ROLE_NOT_FOUND, "Role was not found")
    val roleName = requireText(name, "name")
    if (roles.list(productId).any { it.code != code && it.name == roleName }) {
      throw IamException(IamErrorCode.ROLE_CONFLICT, "A role with this name already exists")
    }
    val snapshot = currentCatalog(productId)
    val updated =
      current.copy(
        name = roleName,
        description = description,
        permissions = copyPermissions(snapshot, permissions),
        catalogVersion = snapshot.version,
      ).normalized()
    val holders =
      memberships.listByProduct(productId).filter { membership ->
        membership.state == MembershipState.ACTIVE && code in membership.roles
      }
    unitOfWork.write {
      roles.save(updated)
      holders.forEach { membership ->
        invalidations.append(
          AccessContextInvalidated(
            invalidationId = invalidationIds.next(),
            productId = membership.productId,
            tenantId = membership.tenantId,
            userId = membership.userId,
            occurredAt = clock.instant(),
            reason = AccessContextInvalidated.ROLE_DEFINITION_CHANGED,
          ),
        )
      }
    }
    log.info(
      "iam.role.replaced product={} role={} holders={}",
      updated.productId,
      updated.code,
      holders.size,
    )
    return updated
  }

  private fun currentCatalog(productId: String): CatalogSnapshot =
    catalog.find(productId)
      ?: throw IamException(IamErrorCode.CATALOG_UNAVAILABLE, "The current catalog cannot be read")

  private fun copyPermissions(snapshot: CatalogSnapshot, requested: List<String>): List<RolePermission> {
    val codes = requested.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    val known = snapshot.permissions.associateBy { it.code }
    val unknown = codes.filter { it !in known }
    if (unknown.isNotEmpty()) {
      throw IamException(IamErrorCode.UNKNOWN_PERMISSION, "Permission is not in the current catalog")
    }
    return codes.map { code ->
      RolePermission(
        code = code,
        commercialFeature = known.getValue(code).commercialFeature,
        copiedFromCatalog = true,
      )
    }
  }

  private fun requireText(value: String, name: String): String {
    val normalized = value.trim()
    if (normalized.isEmpty()) {
      throw IamException(IamErrorCode.INVALID_REQUEST, "$name is required")
    }
    return normalized
  }

  private fun resolveProduct(claims: UserTokenClaims): String {
    if (claims.tokenUse != "access") {
      throw IamException(IamErrorCode.INVALID_TOKEN_USE, "JWT token_use must be access")
    }
    val clientId = claims.clientId?.trim().orEmpty()
    if (machineClients.productCodeForMachineClient(clientId) != null) {
      throw IamException(IamErrorCode.INVALID_CLIENT_TYPE, "Role governance requires a human access token")
    }
    val productId =
      humanClients.productCodeForHumanClient(clientId)?.trim()?.lowercase()
        ?: throw IamException(IamErrorCode.UNKNOWN_CLIENT, "Unknown human client_id")
    val subject = claims.subject.trim()
    if (subject.isEmpty()) {
      throw IamException(IamErrorCode.INVALID_REQUEST, "Token subject is required")
    }
    val identity =
      identities.findByProductAndSubject(productId, subject)
        ?: throw IamException(IamErrorCode.IDENTITY_NOT_FOUND, "No identity for this product and subject")
    if (!identity.active || identity.userId.isBlank()) {
      throw IamException(IamErrorCode.ACCESS_DENIED, "Identity is not active")
    }
    return productId
  }

  companion object {
    private val log = LoggerFactory.getLogger(ProductRoleService::class.java)
  }
}
