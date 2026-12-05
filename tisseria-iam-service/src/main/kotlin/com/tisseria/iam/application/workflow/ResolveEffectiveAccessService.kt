package com.tisseria.iam.application.workflow

import com.tisseria.iam.domain.api.ResolveEffectiveAccessApi
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.AccessContext
import com.tisseria.iam.domain.model.EntitlementKind
import com.tisseria.iam.domain.model.EntitlementRequirement
import com.tisseria.iam.domain.model.PermissionCommercialRule
import com.tisseria.iam.domain.model.ProductPermissionCatalog
import com.tisseria.iam.domain.model.RolePermission
import com.tisseria.iam.domain.model.UserTokenClaims
import com.tisseria.iam.domain.service.EffectiveAccessCalculator
import com.tisseria.iam.domain.spi.EntitlementResolverSpi
import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MachineClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MembershipResolverSpi
import com.tisseria.iam.domain.spi.PermissionCatalogSpi
import com.tisseria.iam.domain.spi.ProductIdentityMappingSpi
import com.tisseria.iam.domain.spi.RolePermissionResolverSpi
import java.time.Clock
import com.tisseria.iam.domain.spi.LocalHumanAccessProvisioner
import java.time.Duration
import java.time.Instant
import org.slf4j.LoggerFactory

class ResolveEffectiveAccessService(
  private val humanClientRegistry: HumanClientProductRegistrySpi,
  private val machineClientRegistry: MachineClientProductRegistrySpi,
  private val identityMappings: ProductIdentityMappingSpi,
  private val memberships: MembershipResolverSpi,
  private val rolePermissions: RolePermissionResolverSpi,
  private val catalog: PermissionCatalogSpi,
  private val entitlements: EntitlementResolverSpi,
  private val accessGuard: AccountAccessGuard,
  private val calculator: EffectiveAccessCalculator,
  private val clock: Clock,
  private val defaultTtl: Duration = DEFAULT_TTL,
  private val requiredMachineScope: String = DEFAULT_MACHINE_SCOPE,
  private val localHumanAccessProvisioner: LocalHumanAccessProvisioner? = null,
) : ResolveEffectiveAccessApi {

  override fun resolveForHuman(callerClaims: UserTokenClaims, tenantId: String): AccessContext {
    if (callerClaims.tokenUse != "access") {
      throw IamException(IamErrorCode.INVALID_TOKEN_USE, "JWT token_use must be access")
    }
    val clientId = callerClaims.clientId?.trim().orEmpty()
    if (clientId.isEmpty()) {
      throw IamException(IamErrorCode.UNKNOWN_CLIENT, "JWT client_id is required")
    }
    if (machineClientRegistry.productCodeForMachineClient(clientId) != null) {
      throw IamException(IamErrorCode.INVALID_CLIENT_TYPE, "Machine tokens cannot access human access context")
    }
    val productId =
      humanClientRegistry.productCodeForHumanClient(clientId)?.trim()?.lowercase()
        ?: throw IamException(IamErrorCode.UNKNOWN_CLIENT, "Unknown human client_id")

    accessGuard.assertTokenAllowed(callerClaims.username, callerClaims.subject, callerClaims.issuedAt)

    val now = clock.instant()
    val tokenExpiry = callerClaims.expiresAt
    if (tokenExpiry != null && !now.isBefore(tokenExpiry)) {
      throw IamException(IamErrorCode.ACCESS_DENIED, "Access token is expired")
    }

    val normalizedTenant = requireNonBlankTenant(tenantId)
    localHumanAccessProvisioner?.ensureHumanPrincipal(productId, callerClaims.subject.trim())
    val mapping =
      failClosed("identity_mapping") {
        identityMappings.findByProductAndSubject(productId, callerClaims.subject.trim())
      }?.takeIf { it.active }
        ?: throw accessDenied("No active internal identity mapping for caller")

    return resolveEffectiveAccess(
      productId = productId,
      tenantId = normalizedTenant,
      userId = mapping.userId,
      now = now,
      upperBound = tokenExpiry,
      extraSecurityKeys = listOfNotNull(callerClaims.subject, callerClaims.username, callerClaims.email),
    )
  }

  override fun resolveForMachine(
    callerClaims: UserTokenClaims,
    targetUserId: String,
    tenantId: String,
  ): AccessContext {
    if (callerClaims.tokenUse != "access") {
      throw IamException(IamErrorCode.INVALID_TOKEN_USE, "JWT token_use must be access")
    }
    val clientId = callerClaims.clientId?.trim().orEmpty()
    if (clientId.isEmpty()) {
      throw IamException(IamErrorCode.UNKNOWN_CLIENT, "JWT client_id is required")
    }
    if (humanClientRegistry.productCodeForHumanClient(clientId) != null) {
      throw IamException(IamErrorCode.INVALID_CLIENT_TYPE, "Human tokens cannot access machine access context")
    }
    val productId =
      machineClientRegistry.productCodeForMachineClient(clientId)?.trim()?.lowercase()
        ?: throw IamException(IamErrorCode.UNKNOWN_CLIENT, "Unknown machine client_id")

    val scope = requiredMachineScope.trim()
    if (scope.isNotEmpty() && scope !in callerClaims.scopes) {
      log.warn("access.context.m2m.scope_missing product={} clientId={}", productId, clientId)
      throw IamException(IamErrorCode.ACCESS_DENIED, "Caller not authorized")
    }

    val normalizedTenant = requireNonBlankTenant(tenantId)
    val normalizedUser = targetUserId.trim()
    if (normalizedUser.isEmpty()) {
      throw accessDenied("Target userId is required")
    }

    return resolveEffectiveAccess(
      productId = productId,
      tenantId = normalizedTenant,
      userId = normalizedUser,
      now = clock.instant(),
      upperBound = null,
      extraSecurityKeys = emptyList(),
    )
  }

  private fun resolveEffectiveAccess(
    productId: String,
    tenantId: String,
    userId: String,
    now: Instant,
    upperBound: Instant?,
    extraSecurityKeys: List<String>,
  ): AccessContext {
    val membership =
      failClosed("membership") {
        memberships.findMembership(productId, tenantId, userId)
      } ?: throw accessDenied("Membership not found or inaccessible")

    if (!membership.isFullyActive() || membership.productId.trim().lowercase() != productId) {
      throw accessDenied("User, tenant or membership is not active for product")
    }

    val securityKeys =
      (membership.securityIdentifiers + extraSecurityKeys + userId)
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .toSet()

    val blocked =
      failClosed("account_security") {
        securityKeys.any { accessGuard.requiresPasswordChange(it) }
      }
    if (blocked) {
      log.warn("access.context.blocked product={} tenant={}", productId, tenantId)
      throw accessDenied("Caller, product or membership not authorized")
    }

    val grants =
      failClosed("role_permissions") {
        if (membership.roles.isEmpty()) emptyList()
        else rolePermissions.resolveGrants(productId, membership.roles)
      }
    val grantedPermissions = grants.map { it.code }.toSet()
    val productCatalog = catalogFor(productId, grants)

    val tenantEntitlements =
      failClosed("entitlements") {
        entitlements.findEntitlements(productId, tenantId, now)
      }

    return calculator.calculate(
      membership = membership,
      roleGrantedPermissions = grantedPermissions,
      catalog = productCatalog,
      entitlements = tenantEntitlements,
      now = now,
      defaultTtl = defaultTtl,
      upperBound = upperBound,
    )
  }

  private fun catalogFor(productId: String, grants: List<RolePermission>): ProductPermissionCatalog {
    if (grants.isNotEmpty() && grants.all { it.copiedFromCatalog }) {
      return ProductPermissionCatalog(productId, commercialRules(grants))
    }
    val stored =
      failClosed("permission_catalog") {
        catalog.findCatalog(productId)
      } ?: throw unavailable("Permission catalog unavailable for product $productId")
    if (grants.none { it.copiedFromCatalog }) {
      return stored
    }
    val rules = stored.rulesByPermission.toMutableMap()
    grants.filter { it.copiedFromCatalog }.forEach { grant ->
      val feature = grant.commercialFeature
      if (feature == null) {
        rules.remove(grant.code)
      } else {
        rules[grant.code] = commercialRule(grant.code, feature)
      }
    }
    return stored.copy(rulesByPermission = rules)
  }

  private fun commercialRules(grants: List<RolePermission>): Map<String, PermissionCommercialRule> =
    grants.mapNotNull { grant ->
      val feature = grant.commercialFeature ?: return@mapNotNull null
      grant.code to commercialRule(grant.code, feature)
    }.toMap()

  private fun commercialRule(permission: String, feature: String): PermissionCommercialRule =
    PermissionCommercialRule(
      permission = permission,
      requiredEntitlements = setOf(EntitlementRequirement(feature, EntitlementKind.OPTION)),
    )

  private fun requireNonBlankTenant(tenantId: String): String =
    tenantId.trim().takeIf { it.isNotEmpty() }
      ?: throw accessDenied("Tenant is required")

  private fun accessDenied(reason: String): IamException {
    log.warn("access.context.denied reason={}", reason)
    return IamException(
      IamErrorCode.ACCESS_DENIED,
      "Caller, product or membership not authorized; no resource existence disclosure",
    )
  }

  private fun unavailable(detail: String): IamException {
    log.error("access.context.unavailable detail={}", detail)
    return IamException(
      IamErrorCode.ACCESS_CONTEXT_UNAVAILABLE,
      "Required dependency unavailable; fail closed",
    )
  }

  private inline fun <T> failClosed(dependency: String, block: () -> T): T =
    try {
      block()
    } catch (ex: IamException) {
      throw ex
    } catch (ex: Exception) {
      log.error("access.context.dependency_error dependency={}", dependency, ex)
      throw IamException(
        IamErrorCode.ACCESS_CONTEXT_UNAVAILABLE,
        "Required dependency unavailable; fail closed",
      )
    }

  companion object {
    val DEFAULT_TTL: Duration = Duration.ofMinutes(5)
    const val DEFAULT_MACHINE_SCOPE: String = "access-context.resolve"
    private val log = LoggerFactory.getLogger(ResolveEffectiveAccessService::class.java)
  }
}
