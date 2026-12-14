package com.tisseria.iam.application.workflow

import com.tisseria.iam.domain.api.ResolveEffectiveAccessApi
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.AccessContext
import com.tisseria.iam.domain.model.ActiveMembership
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
import com.tisseria.iam.domain.spi.RolePermissionResolverSpi
import java.time.Clock
import java.time.Duration
import java.time.Instant
import org.slf4j.LoggerFactory

class ResolveEffectiveAccessService(
  private val humanClientRegistry: HumanClientProductRegistrySpi,
  private val machineClientRegistry: MachineClientProductRegistrySpi,
  private val memberships: MembershipResolverSpi,
  private val rolePermissions: RolePermissionResolverSpi,
  private val catalog: PermissionCatalogSpi,
  private val entitlements: EntitlementResolverSpi,
  private val accessGuard: AccountAccessGuard,
  private val calculator: EffectiveAccessCalculator,
  private val clock: Clock,
  private val defaultTtl: Duration = DEFAULT_TTL,
  private val requiredMachineScope: String = DEFAULT_MACHINE_SCOPE,
  private val actingProduct: HumanActingProduct? = null,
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
      actingProduct?.resolve(callerClaims)
        ?: humanClientRegistry.productCodeForHumanClient(clientId)?.trim()?.lowercase()
        ?: throw IamException(IamErrorCode.UNKNOWN_CLIENT, "Unknown human client_id")

    accessGuard.assertTokenAllowed(callerClaims.username, callerClaims.subject, callerClaims.issuedAt)

    val now = clock.instant()
    val tokenExpiry = callerClaims.expiresAt
    if (tokenExpiry != null && !now.isBefore(tokenExpiry)) {
      throw IamException(IamErrorCode.ACCESS_DENIED, "Access token is expired")
    }

    val normalizedTenant = requireNonBlankTenant(tenantId)
    val externalId = callerClaims.subject.trim()
    if (externalId.isEmpty()) {
      throw accessDenied("Token subject is required")
    }

    return resolveEffectiveAccess(
      productId = productId,
      tenantId = normalizedTenant,
      membershipLookup = {
        lookupHumanMembership(
          productId = productId,
          tenantId = normalizedTenant,
          callerClaims = callerClaims,
        )
      },
      now = now,
      upperBound = tokenExpiry,
      extraSecurityKeys =
        listOfNotNull(
          externalId,
          callerClaims.membershipId,
          callerClaims.preferredUsername,
          callerClaims.username,
          callerClaims.email,
        ),
    )
  }

  private fun lookupHumanMembership(
    productId: String,
    tenantId: String,
    callerClaims: UserTokenClaims,
  ): ActiveMembership? {
    val membershipId = callerClaims.membershipId?.trim().orEmpty()
    if (membershipId.isNotEmpty()) {
      memberships.findMembershipByMembershipId(productId, tenantId, membershipId)?.let { return it }
    }
    val candidateKeys =
      linkedSetOf<String>().apply {
        add(callerClaims.subject.trim())
        callerClaims.preferredUsername?.trim()?.takeIf { it.isNotEmpty() }?.let { add(it) }
        callerClaims.username?.trim()?.takeIf { it.isNotEmpty() }?.let { add(it) }
        callerClaims.email?.trim()?.takeIf { it.isNotEmpty() }?.let { add(it) }
      }
    for (key in candidateKeys) {
      if (key.isEmpty()) {
        continue
      }
      memberships.findMembershipByExternalId(productId, tenantId, key)?.let { return it }
    }
    return null
  }

  override fun resolveForMachine(
    callerClaims: UserTokenClaims,
    targetMembershipId: String,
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
    val normalizedMembership = targetMembershipId.trim()
    if (normalizedMembership.isEmpty()) {
      throw accessDenied("Target membershipId is required")
    }

    return resolveEffectiveAccess(
      productId = productId,
      tenantId = normalizedTenant,
      membershipLookup = {
        memberships.findMembershipByMembershipId(productId, normalizedTenant, normalizedMembership)
      },
      now = clock.instant(),
      upperBound = null,
      extraSecurityKeys = emptyList(),
    )
  }

  private fun resolveEffectiveAccess(
    productId: String,
    tenantId: String,
    membershipLookup: () -> com.tisseria.iam.domain.model.ActiveMembership?,
    now: Instant,
    upperBound: Instant?,
    extraSecurityKeys: List<String>,
  ): AccessContext {
    val membership =
      failClosed("membership") {
        membershipLookup()
      } ?: throw accessDenied("Membership not found or inaccessible")

    if (!membership.isFullyActive() || membership.productId.trim().lowercase() != productId) {
      throw accessDenied("User, tenant or membership is not active for product")
    }

    val securityKeys =
      (membership.securityIdentifiers + extraSecurityKeys + membership.membershipId + membership.externalId)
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