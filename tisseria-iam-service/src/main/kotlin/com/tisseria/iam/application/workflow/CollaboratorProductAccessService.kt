package com.tisseria.iam.application.workflow

import com.tisseria.iam.domain.api.CollaboratorProductAccessApi
import com.tisseria.iam.domain.api.CollaboratorProductAccessSummaryView
import com.tisseria.iam.domain.api.CollaboratorProductAccessView
import com.tisseria.iam.domain.api.CollaboratorProductEntryView
import com.tisseria.iam.domain.api.CollaboratorRoleOptionView
import com.tisseria.iam.domain.api.CollaboratorTenantAccessView
import com.tisseria.iam.domain.api.ProductGrant
import com.tisseria.iam.domain.api.ProductGrantApi
import com.tisseria.iam.domain.api.ProductGrantKey
import com.tisseria.iam.domain.api.ResolveEffectiveAccessApi
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.AccessContextInvalidated
import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.domain.model.MembershipOrigin
import com.tisseria.iam.domain.model.MembershipState
import com.tisseria.iam.domain.model.UserTokenClaims
import com.tisseria.iam.domain.spi.AccessInvalidationOutboxSpi
import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi
import com.tisseria.iam.domain.spi.InvalidationIdGeneratorSpi
import com.tisseria.iam.domain.spi.MachineClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MembershipIdGeneratorSpi
import com.tisseria.iam.domain.spi.MembershipRepositorySpi
import com.tisseria.iam.domain.spi.MembershipUnitOfWorkSpi
import com.tisseria.iam.domain.spi.PermissionCatalogSpi
import com.tisseria.iam.domain.spi.ProductGrantStore
import com.tisseria.iam.domain.spi.RoleRepositorySpi
import java.time.Clock

class CollaboratorProductAccessService(
  private val grantStore: ProductGrantStore,
  private val productGrants: ProductGrantApi,
  private val memberships: MembershipRepositorySpi,
  private val roles: RoleRepositorySpi,
  private val catalog: PermissionCatalogSpi,
  private val humans: HumanClientProductRegistrySpi,
  private val machines: MachineClientProductRegistrySpi,
  private val effectiveAccess: ResolveEffectiveAccessApi,
  private val accessGuard: AccountAccessGuard,
  private val membershipIds: MembershipIdGeneratorSpi,
  private val unitOfWork: MembershipUnitOfWorkSpi,
  private val invalidations: AccessInvalidationOutboxSpi,
  private val invalidationIds: InvalidationIdGeneratorSpi,
  private val clock: Clock,
  private val platformAuthorityTenant: String?,
  private val actingProduct: HumanActingProduct? = null,
) : CollaboratorProductAccessApi {

  override fun listTargetRoles(
    caller: UserTokenClaims,
    tenantId: String,
    targetProductId: String,
  ): List<CollaboratorRoleOptionView> {
    val tenant = requireText(tenantId, "tenantId")
    val target = normalizeProduct(targetProductId)
    val sourceProductId = callerProduct(caller)
    val globalAdmin = isGlobalAdmin(caller, tenant)
    if (!globalAdmin && !hasPermission(caller, sourceProductId, tenant, ProductGrantService.TENANT_MANAGE)) {
      denied()
    }
    if (catalog.findCatalog(target) == null) invalid("Unknown target product")
    return roles.list(target)
      .map { CollaboratorRoleOptionView(code = it.code, name = it.name.ifBlank { it.code }) }
      .sortedBy { it.name.lowercase() }
  }

  override fun get(caller: UserTokenClaims, tenantId: String, subject: String): CollaboratorProductAccessView {
    val tenant = requireText(tenantId, "tenantId")
    val normalizedSubject = requireText(subject, "subject")
    val sourceProductId = callerProduct(caller)
    val globalAdmin = isGlobalAdmin(caller, tenant)
    if (!globalAdmin && !hasPermission(caller, sourceProductId, tenant, ProductGrantService.TENANT_MANAGE)) {
      denied()
    }

    val productCodes =
      if (globalAdmin) {
        (listOf(sourceProductId) + catalog.listProductCodes())
          .map { it.trim().lowercase() }
          .filter { it.isNotEmpty() }
          .distinct()
          .sortedWith(compareBy<String>({ it != sourceProductId }, { it }))
      } else {
        listOf(sourceProductId)
      }

    val entries = productCodes.map { productId ->
      buildProductEntry(
        sourceProductId = sourceProductId,
        targetProductId = productId,
        subject = normalizedSubject,
        restrictToTenant = if (globalAdmin) null else tenant,
      )
    }

    val accessibleProducts = entries.count { it.accessibleTenantCount > 0 }
    val authorizedTenants = entries.sumOf { it.accessibleTenantCount }
    val assignedRoles = entries.sumOf { product -> product.tenants.filter { it.enabled }.sumOf { it.roles.size } }

    return CollaboratorProductAccessView(
      sourceProductId = sourceProductId,
      subject = normalizedSubject,
      summary = CollaboratorProductAccessSummaryView(
        accessibleProducts = accessibleProducts,
        authorizedTenants = authorizedTenants,
        assignedRoles = assignedRoles,
      ),
      products = entries,
    )
  }

  override fun updateTenantAccess(
    caller: UserTokenClaims,
    tenantId: String,
    subject: String,
    targetProductId: String,
    targetTenantId: String,
    enabled: Boolean,
    roles: Set<String>,
  ): CollaboratorProductAccessView {
    val callerTenant = requireText(tenantId, "tenantId")
    val normalizedSubject = requireText(subject, "subject")
    val targetProduct = normalizeProduct(targetProductId)
    val targetTenant = requireText(targetTenantId, "targetTenantId")
    val sourceProductId = callerProduct(caller)

    val globalAdmin = isGlobalAdmin(caller, callerTenant)
    if (!globalAdmin) {
      val sameClient = targetTenant == callerTenant
      val canManage = hasPermission(caller, sourceProductId, callerTenant, ProductGrantService.TENANT_MANAGE)
      if (!sameClient || !canManage) denied()
    }

    if (targetProduct != sourceProductId && catalog.findCatalog(targetProduct) == null) {
      invalid("Unknown target product")
    }

    val normalizedRoles =
      if (enabled) {
        roles.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
      } else {
        emptySet()
      }

    if (enabled && normalizedRoles.isNotEmpty()) {
      val knownRoles = this.roles.list(targetProduct).map { it.code }.toSet()
      val unknown = normalizedRoles.filterNot { it in knownRoles }
      if (unknown.isNotEmpty()) {
        invalid("Unknown roles for product $targetProduct: ${unknown.joinToString(",")}")
      }
    }

    if (targetProduct != sourceProductId) {
      syncCrossProductGrant(caller, sourceProductId, normalizedSubject, targetProduct, targetTenant, enabled)
    }

    syncTargetMembership(
      sourceProductId = sourceProductId,
      targetProductId = targetProduct,
      targetTenantId = targetTenant,
      subject = normalizedSubject,
      enabled = enabled,
      requestedRoles = normalizedRoles,
    )

    return get(caller, callerTenant, normalizedSubject)
  }

  private fun syncCrossProductGrant(
    caller: UserTokenClaims,
    sourceProductId: String,
    subject: String,
    targetProductId: String,
    targetTenantId: String,
    enabled: Boolean,
  ) {
    val key = ProductGrantKey(sourceProductId, subject, targetProductId)
    val current = grantStore.find(key)?.grant ?: ProductGrant()
    val knownTenants = discoverTenants(targetProductId, current)
    val updated =
      if (enabled) {
        if (current.productGlobal || targetTenantId in current.tenantIds) {
          current
        } else {
          ProductGrant(productGlobal = false, tenantIds = current.tenantIds + targetTenantId)
        }
      } else {
        if (current.productGlobal) {
          ProductGrant(productGlobal = false, tenantIds = knownTenants.filterNot { it == targetTenantId }.toSet())
        } else if (targetTenantId in current.tenantIds) {
          ProductGrant(productGlobal = false, tenantIds = current.tenantIds - targetTenantId)
        } else {
          current
        }
      }
    if (updated != current) {
      productGrants.replace(caller, key, updated)
    }
  }

  private fun syncTargetMembership(
    sourceProductId: String,
    targetProductId: String,
    targetTenantId: String,
    subject: String,
    enabled: Boolean,
    requestedRoles: Set<String>,
  ) {
    val existing = memberships.findByExternalId(targetProductId, targetTenantId, subject)
    val sourceProfile =
      memberships.listByProduct(sourceProductId).firstOrNull {
        it.externalId == subject && it.state != MembershipState.REMOVED
      }

    unitOfWork.write {
      if (enabled) {
        val next =
          if (existing != null) {
            val nextState =
              when (existing.state) {
                MembershipState.INVITED, MembershipState.ACTIVATION_PENDING -> existing.state
                else -> MembershipState.ACTIVE
              }
            existing.copy(
              roles = requestedRoles,
              state = nextState,
            )
          } else {
            Membership(
              membershipId = membershipIds.next(),
              productId = targetProductId,
              tenantId = targetTenantId,
              externalId = subject,
              roles = requestedRoles,
              state = MembershipState.ACTIVE,
              origin = MembershipOrigin.PLATFORM_GRANT,
              securityIdentifiers = setOf(subject),
              username = sourceProfile?.username,
              firstName = sourceProfile?.firstName,
              lastName = sourceProfile?.lastName,
              phoneNumber = sourceProfile?.phoneNumber,
              email = sourceProfile?.email,
              createdAt = clock.instant(),
            )
          }
        memberships.save(next)
        invalidations.append(
          AccessContextInvalidated(
            invalidationId = invalidationIds.next(),
            productId = targetProductId,
            tenantId = targetTenantId,
            membershipId = next.membershipId,
            reason = AccessContextInvalidated.MEMBERSHIP_ROLES_CHANGED,
            occurredAt = clock.instant(),
          ),
        )
      } else if (existing != null && existing.state != MembershipState.REMOVED) {
        if (targetProductId == sourceProductId) {
          val principal = roles.principalRole(targetProductId)
          if (principal != null && principal in existing.roles && existing.state == MembershipState.ACTIVE) {
            val otherActivePrincipals =
              memberships.listByTenant(targetProductId, targetTenantId).count {
                it.membershipId != existing.membershipId &&
                  it.state == MembershipState.ACTIVE &&
                  principal in it.roles
              }
            if (otherActivePrincipals == 0) {
              throw IamException(
                IamErrorCode.MEMBERSHIP_CONFLICT,
                "Cannot revoke access for the last active principal on this tenant",
              )
            }
          }
        }
        val suspended = existing.copy(state = MembershipState.SUSPENDED, roles = emptySet())
        memberships.save(suspended)
        invalidations.append(
          AccessContextInvalidated(
            invalidationId = invalidationIds.next(),
            productId = targetProductId,
            tenantId = targetTenantId,
            membershipId = suspended.membershipId,
            reason = AccessContextInvalidated.MEMBERSHIP_SUSPENDED,
            occurredAt = clock.instant(),
          ),
        )
      }
    }
  }

  private fun buildProductEntry(
    sourceProductId: String,
    targetProductId: String,
    subject: String,
    restrictToTenant: String?,
  ): CollaboratorProductEntryView {
    val isNative = targetProductId == sourceProductId
    val grant =
      if (isNative) {
        ProductGrant()
      } else {
        grantStore.find(ProductGrantKey(sourceProductId, subject, targetProductId))?.grant ?: ProductGrant()
      }
    val allProductMemberships = memberships.listByProduct(targetProductId)
    val knownTenants =
      if (restrictToTenant != null) {
        listOf(restrictToTenant)
      } else {
        discoverTenants(targetProductId, grant, allProductMemberships)
      }
    val availableRoles =
      roles.list(targetProductId)
        .map { CollaboratorRoleOptionView(code = it.code, name = it.name.ifBlank { it.code }) }
        .sortedBy { it.name.lowercase() }

    val membershipsByTenant =
      allProductMemberships
        .filter { it.externalId == subject }
        .associateBy { it.tenantId }

    val tenantViews =
      knownTenants.map { tenant ->
        val membership = membershipsByTenant[tenant]
        val membershipActive =
          membership != null && membership.state in ENABLED_MEMBERSHIP_STATES
        val membershipBlocksGrant = membership != null && !membershipActive
        val enabled =
          membershipActive || (!isNative && !membershipBlocksGrant && grant.allows(tenant))
        CollaboratorTenantAccessView(
          tenantId = tenant,
          enabled = enabled,
          membershipId = membership?.membershipId,
          membershipState = membership?.state,
          roles =
            membership
              ?.takeUnless { it.state == MembershipState.REMOVED }
              ?.roles
              .orEmpty()
              .sorted(),
        )
      }

    return CollaboratorProductEntryView(
      productId = targetProductId,
      displayName = formatDisplayName(targetProductId),
      productGlobal = grant.productGlobal,
      accessibleTenantCount = tenantViews.count { it.enabled },
      totalTenantCount = tenantViews.size,
      availableRoles = availableRoles,
      tenants = tenantViews,
    )
  }

  private fun discoverTenants(
    productId: String,
    grant: ProductGrant,
    productMemberships: List<Membership> = memberships.listByProduct(productId),
  ): List<String> =
    (
      productMemberships
        .filter { it.state != MembershipState.REMOVED }
        .map { it.tenantId } +
        grant.tenantIds
      )
      .map { it.trim() }
      .filter { it.isNotEmpty() }
      .distinct()
      .sorted()

  private fun callerProduct(caller: UserTokenClaims): String {
    val client = caller.clientId?.trim()?.takeIf { it.isNotEmpty() } ?: denied()
    if (caller.tokenUse != "access" || machines.productCodeForMachineClient(client) != null ||
      caller.expiresAt?.let { !clock.instant().isBefore(it) } == true
    ) denied()
    val source =
      actingProduct?.resolve(caller)
        ?: humans.productCodeForHumanClient(client)?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        ?: denied()
    val subject = caller.subject.trim().takeIf { it.isNotEmpty() } ?: denied()
    accessGuard.assertTokenAllowed(caller.username, subject, caller.issuedAt)
    return source
  }

  private fun isGlobalAdmin(caller: UserTokenClaims, callerTenant: String): Boolean {
    val authorityTenant = platformAuthorityTenant?.takeIf { it.isNotBlank() }
    if (authorityTenant != null && holdsPlatformPermission(caller, authorityTenant, ProductGrantService.GLOBAL_MANAGE)) {
      return true
    }
    return holdsPlatformPermission(caller, callerTenant, ProductGrantService.GLOBAL_MANAGE)
  }

  /**
   * Le droit de plateforme se lit sur le produit Tisseria, même si la requête agit pour un autre produit.
   */
  private fun holdsPlatformPermission(caller: UserTokenClaims, tenant: String, permission: String): Boolean {
    val acting = actingProduct?.resolve(caller)
    if (acting == null || acting == PLATFORM_PRODUCT) {
      return hasPermission(caller, PLATFORM_PRODUCT, tenant, permission)
    }
    val subject = caller.subject.trim().takeIf { it.isNotEmpty() } ?: return false
    val membership = memberships.findByExternalId(PLATFORM_PRODUCT, tenant, subject) ?: return false
    if (membership.state != MembershipState.ACTIVE) return false
    if (permission !in roles.resolvePermissions(PLATFORM_PRODUCT, membership.roles)) return false
    val rule = catalog.findCatalog(PLATFORM_PRODUCT)?.rulesByPermission?.get(permission)
    return rule == null || !rule.isCommercial
  }

  private fun hasPermission(caller: UserTokenClaims, product: String, tenant: String, permission: String): Boolean =
    try {
      val context = effectiveAccess.resolveForHuman(
        caller.copy(membershipId = null, preferredUsername = null, email = null, username = null),
        tenant,
      )
      context.productId == product && permission in context.effectivePermissions
    } catch (e: IamException) {
      if (e.code != IamErrorCode.ACCESS_DENIED) throw e
      false
    }

  private fun formatDisplayName(productId: String): String =
    productId
      .split('-', '_')
      .filter { it.isNotEmpty() }
      .joinToString(" ") { part -> part.replaceFirstChar { it.uppercase() } }

  private fun normalizeProduct(value: String): String =
    value.trim().lowercase().takeIf { it.matches(Regex("[a-z0-9][a-z0-9-]{0,62}")) } ?: invalid("Invalid product")

  private fun requireText(value: String, field: String): String =
    value.trim().takeIf { it.isNotEmpty() && it.length <= 256 } ?: invalid("Invalid $field")

  private fun denied(): Nothing = throw IamException(IamErrorCode.ACCESS_DENIED, "Outside grant administration scope")
  private fun invalid(message: String): Nothing = throw IamException(IamErrorCode.INVALID_REQUEST, message)

  companion object {
    private const val PLATFORM_PRODUCT = "tisseria"
    private val ENABLED_MEMBERSHIP_STATES =
      setOf(MembershipState.ACTIVE, MembershipState.INVITED, MembershipState.ACTIVATION_PENDING, MembershipState.PENDING)
  }
}
