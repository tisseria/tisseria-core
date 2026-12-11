package com.tisseria.iam.usecase

import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.model.ActiveMembership
import com.tisseria.iam.domain.model.EntitlementKind
import com.tisseria.iam.domain.model.EntitlementRequirement
import com.tisseria.iam.domain.model.EntitlementSource
import com.tisseria.iam.domain.model.PermissionCommercialRule
import com.tisseria.iam.domain.model.ProductIdentityMapping
import com.tisseria.iam.domain.model.ProductPermissionCatalog
import com.tisseria.iam.domain.model.RestrictionReason
import com.tisseria.iam.domain.model.TenantEntitlement
import com.tisseria.iam.tester.EffectiveAccessTester
import java.time.Duration
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

abstract class EffectiveAccessUseCase {
  protected abstract val tester: EffectiveAccessTester

  @BeforeEach
  fun reset() = tester.clear()

  @Test
  fun `EA-01 H2M resolves membership by externalId and caps validUntil by token expiry`() {
    // GIVEN
    seedBaseEscaliaCatalog()
    tester.givenMembership(
      ActiveMembership(
        productId = "escalia",
        tenantId = "tenant-001",
        membershipId = "membership-001",
        externalId = "cognito-sub-001",
        roles = setOf("PROPERTY_MANAGER"),
      ),
    )
    tester.givenRolePermissions("escalia", "PROPERTY_MANAGER", setOf("leases-read", "reports-export"))
    tester.givenEntitlements(
      "escalia",
      "tenant-001",
      listOf(
        TenantEntitlement(
          code = "pro-plan",
          source = EntitlementSource.SUBSCRIPTION,
          startsAt = tester.now().minusSeconds(3600),
          endsAt = tester.now().plusSeconds(7200),
        ),
      ),
    )
    val shortTokenExpiry = tester.now().plusSeconds(90)

    // WHEN
    val result = tester.resolveAsHuman("escalia-human-client-01", "cognito-sub-001", "tenant-001", shortTokenExpiry)

    // THEN
    result
      .assertIdentity("escalia", "tenant-001", "membership-001")
      .assertRoles("PROPERTY_MANAGER")
      .assertEffectivePermissions("leases-read", "reports-export")
      .assertNoRestrictions()
      .assertValidUntil(shortTokenExpiry)
  }

  @Test
  fun `EA-02 M2M with access-context resolve scope resolves target user context`() {
    // GIVEN
    seedBaseEscaliaCatalog()
    tester.givenMembership(
      ActiveMembership(
        productId = "escalia",
        tenantId = "tenant-001",
        membershipId = "membership-001",
        externalId = "cognito-sub-001",
        roles = setOf("PROPERTY_MANAGER"),
      ),
    )
    tester.givenRolePermissions("escalia", "PROPERTY_MANAGER", setOf("leases-read"))
    tester.givenEntitlements("escalia", "tenant-001", emptyList())

    // WHEN
    val result = tester.resolveAsMachine("escalia-machine-client-01", "membership-001", "tenant-001")

    // THEN
    result
      .assertIdentity("escalia", "tenant-001", "membership-001")
      .assertEffectivePermissions("leases-read")
      .assertNoRestrictions()
      .assertValidUntil(tester.now().plus(Duration.ofMinutes(5)))
  }

  @Test
  fun `EA-03 rejects missing M2M scope, wrong caller type, and cross-product access`() {
    // GIVEN
    seedBaseEscaliaCatalog()
    tester.givenMembership(
      ActiveMembership("escalia", "tenant-001", "membership-001", externalId = "cognito-sub-001", setOf("PROPERTY_MANAGER")),
    )

    // WHEN / THEN
    tester.assertMachineCallFails(
      clientId = "escalia-machine-client-01",
      targetMembershipId = "membership-001",
      tenantId = "tenant-001",
      scopes = listOf("tisseria-iam/authentication"),
      expected = IamErrorCode.ACCESS_DENIED,
    )
    tester.assertMachineCallFails(
      clientId = "escalia-human-client-01",
      targetMembershipId = "membership-001",
      tenantId = "tenant-001",
      scopes = listOf("access-context.resolve"),
      expected = IamErrorCode.INVALID_CLIENT_TYPE,
    )
    tester.assertHumanCallFails(
      clientId = "escalia-machine-client-01",
      subject = "cognito-sub-001",
      tenantId = "tenant-001",
      expected = IamErrorCode.INVALID_CLIENT_TYPE,
    )
    // Token tisseria cannot read escalia membership
    tester.assertMachineCallFails(
      clientId = "2hppfq6s3otnsknahm74e0uric",
      targetMembershipId = "membership-001",
      tenantId = "tenant-001",
      scopes = listOf("access-context.resolve"),
      expected = IamErrorCode.ACCESS_DENIED,
    )
  }

  @Test
  fun `EA-04 rejects inactive tenant, inactive membership, and compromised user in both H2M and M2M`() {
    // GIVEN
    seedBaseEscaliaCatalog()
    tester.givenMembership(
      ActiveMembership("escalia", "tenant-inactive", "m-1", externalId = "sub-inactive", setOf("PROPERTY_MANAGER"), tenantActive = false),
    )
    tester.givenMembership(
      ActiveMembership(
        productId = "escalia",
        tenantId = "tenant-001",
        membershipId = "m-2",
        externalId = "sub-blocked",
        roles = setOf("PROPERTY_MANAGER"),
        securityIdentifiers = setOf("sub-blocked"),
      ),
    )
    tester.givenUserCompromised("sub-blocked")

    // WHEN / THEN
    tester.assertHumanCallFails("escalia-human-client-01", "sub-inactive", "tenant-inactive", IamErrorCode.ACCESS_DENIED)
    tester.assertHumanCallFails("escalia-human-client-01", "sub-blocked", "tenant-001", IamErrorCode.ACCESS_REVOKED)
    tester.assertMachineCallFails(
      clientId = "escalia-machine-client-01",
      targetMembershipId = "m-2",
      tenantId = "tenant-001",
      scopes = listOf("access-context.resolve"),
      expected = IamErrorCode.ACCESS_DENIED,
    )
  }

  @Test
  fun `EA-06 tisseria human without a stored membership is denied`() {
    // GIVEN
    // WHEN / THEN
    tester.assertHumanCallFails(
      "6e2bvc08qgssveafoh8mpgkaqa",
      "cognito-operator",
      "local",
      IamErrorCode.ACCESS_DENIED,
    )
  }

  @Test
  fun `EA-09 resolves membership by productId and externalId only`() {
    // GIVEN
    tester.givenCatalog(ProductPermissionCatalog("tisseria", emptyMap()))
    tester.givenMembership(
      ActiveMembership(
        productId = "tisseria",
        tenantId = "local",
        membershipId = "mbr-seeded",
        externalId = "cognito-seeded",
        roles = setOf("OWNER"),
        securityIdentifiers = setOf("cognito-seeded"),
      ),
    )
    tester.givenRolePermissions("tisseria", "OWNER", setOf("console-read"))
    tester.givenEntitlements("tisseria", "local", emptyList())

    // WHEN
    val result = tester.resolveAsHuman("6e2bvc08qgssveafoh8mpgkaqa", "cognito-seeded", "local")

    // THEN
    result
      .assertIdentity("tisseria", "local", "mbr-seeded")
      .assertRoles("OWNER")
  }

  @Test
  fun `EA-05 computes expired and missing commercial restrictions with exclusive end boundary and deterministic precedence`() {
    // GIVEN
    val now = tester.now()
    tester.givenCatalog(
      ProductPermissionCatalog(
        productId = "escalia",
        rulesByPermission =
          mapOf(
            "perm-sub-expired" to PermissionCommercialRule("perm-sub-expired", setOf(EntitlementRequirement("plan-a", EntitlementKind.PLAN))),
            "perm-trial-expired" to PermissionCommercialRule("perm-trial-expired", setOf(EntitlementRequirement("trial-a", EntitlementKind.PLAN))),
            "perm-opt-expired" to PermissionCommercialRule("perm-opt-expired", setOf(EntitlementRequirement("opt-a", EntitlementKind.OPTION))),
            "perm-plan-required" to PermissionCommercialRule("perm-plan-required", setOf(EntitlementRequirement("plan-b", EntitlementKind.PLAN), EntitlementRequirement("opt-b", EntitlementKind.OPTION))),
            "perm-opt-required" to PermissionCommercialRule("perm-opt-required", setOf(EntitlementRequirement("opt-c", EntitlementKind.OPTION))),
            "perm-alt-active" to PermissionCommercialRule("perm-alt-active", setOf(EntitlementRequirement("plan-a", EntitlementKind.PLAN), EntitlementRequirement("plan-active", EntitlementKind.PLAN))),
            "perm-multi-expired" to PermissionCommercialRule("perm-multi-expired", setOf(EntitlementRequirement("plan-old", EntitlementKind.PLAN), EntitlementRequirement("opt-recent", EntitlementKind.OPTION))),
            "perm-not-in-role" to PermissionCommercialRule("perm-not-in-role", setOf(EntitlementRequirement("plan-active", EntitlementKind.PLAN))),
          ),
      ),
    )
    tester.givenMembership(
      ActiveMembership("escalia", "tenant-001", "membership-001", externalId = "cognito-sub-001", setOf("ROLE_A", "ROLE_B")),
    )
    tester.givenRolePermissions(
      "escalia",
      "ROLE_A",
      setOf("leases-read", "perm-sub-expired", "perm-trial-expired", "perm-opt-expired", "perm-plan-required"),
    )
    tester.givenRolePermissions(
      "escalia",
      "ROLE_B",
      setOf("leases-read", "perm-opt-required", "perm-alt-active", "perm-multi-expired"),
    )
    val expiredExactlyNow = now // exclusive upper bound: now >= end => expired
    val expiredEarlier = now.minusSeconds(600)
    val expiredRecently = now.minusSeconds(30)
    tester.givenEntitlements(
      "escalia",
      "tenant-001",
      listOf(
        TenantEntitlement("plan-a", EntitlementSource.SUBSCRIPTION, now.minusSeconds(3600), expiredExactlyNow),
        TenantEntitlement("trial-a", EntitlementSource.TRIAL, now.minusSeconds(3600), expiredEarlier),
        TenantEntitlement("opt-a", EntitlementSource.OPTION, now.minusSeconds(3600), expiredEarlier),
        TenantEntitlement("plan-active", EntitlementSource.SUBSCRIPTION, now.minusSeconds(3600), now.plusSeconds(7200)),
        TenantEntitlement("plan-old", EntitlementSource.SUBSCRIPTION, now.minusSeconds(3600), expiredEarlier),
        TenantEntitlement("opt-recent", EntitlementSource.OPTION, now.minusSeconds(3600), expiredRecently),
      ),
    )

    // WHEN
    val result = tester.resolveAsMachine("escalia-machine-client-01", "membership-001", "tenant-001")

    // THEN — commercial entitlement never creates perm-not-in-role
    result
      .assertRoles("ROLE_A", "ROLE_B")
      .assertEffectivePermissions("leases-read", "perm-alt-active")
      .assertRestricted("perm-sub-expired", RestrictionReason.SUBSCRIPTION_EXPIRED, expiredExactlyNow)
      .assertRestricted("perm-trial-expired", RestrictionReason.TRIAL_EXPIRED, expiredEarlier)
      .assertRestricted("perm-opt-expired", RestrictionReason.OPTION_EXPIRED, expiredEarlier)
      .assertRestricted("perm-plan-required", RestrictionReason.PLAN_REQUIRED, null)
      .assertRestricted("perm-opt-required", RestrictionReason.OPTION_REQUIRED, null)
      .assertRestricted("perm-multi-expired", RestrictionReason.OPTION_EXPIRED, expiredRecently)
  }

  @Test
  fun `EA-06 caps validUntil on upcoming entitlement expiration and future activation`() {
    // GIVEN
    seedBaseEscaliaCatalog()
    tester.givenMembership(
      ActiveMembership("escalia", "tenant-001", "membership-001", externalId = "cognito-sub-001", setOf("PROPERTY_MANAGER")),
    )
    tester.givenRolePermissions("escalia", "PROPERTY_MANAGER", setOf("leases-read", "reports-export"))
    val futureActivation = tester.now().plusSeconds(45)
    tester.givenEntitlements(
      "escalia",
      "tenant-001",
      listOf(
        TenantEntitlement("pro-plan", EntitlementSource.SUBSCRIPTION, futureActivation, futureActivation.plusSeconds(3600)),
      ),
    )

    // WHEN
    val beforeActivation = tester.resolveAsMachine("escalia-machine-client-01", "membership-001", "tenant-001")

    // THEN — restricted now, validUntil capped at future activation
    beforeActivation
      .assertEffectivePermissions("leases-read")
      .assertRestricted("reports-export", RestrictionReason.PLAN_REQUIRED, null)
      .assertValidUntil(futureActivation)

    // WHEN — clock advances to activation time
    tester.advanceClock(Duration.ofSeconds(45))
    val afterActivation = tester.resolveAsMachine("escalia-machine-client-01", "membership-001", "tenant-001")

    // THEN — now granted
    afterActivation
      .assertEffectivePermissions("leases-read", "reports-export")
      .assertNoRestrictions()
  }

  @Test
  fun `EA-07 returns empty collections when active membership has no roles`() {
    // GIVEN
    seedBaseEscaliaCatalog()
    tester.givenMembership(
      ActiveMembership("escalia", "tenant-001", "membership-001", externalId = "cognito-sub-001", emptySet()),
    )

    // WHEN
    val result = tester.resolveAsMachine("escalia-machine-client-01", "membership-001", "tenant-001")

    // THEN
    result
      .assertRoles()
      .assertEffectivePermissions()
      .assertNoRestrictions()
  }

  @Test
  fun `EA-08 fails closed with ACCESS_CONTEXT_UNAVAILABLE when required dependency is unavailable`() {
    // GIVEN
    seedBaseEscaliaCatalog()
    tester.givenMembership(
      ActiveMembership("escalia", "tenant-001", "membership-001", externalId = "cognito-sub-001", setOf("PROPERTY_MANAGER")),
    )
    tester.givenRolePermissions("escalia", "PROPERTY_MANAGER", setOf("leases-read"))
    tester.givenEntitlementStoreUnavailable()

    // WHEN / THEN
    tester.assertMachineCallFails(
      clientId = "escalia-machine-client-01",
      targetMembershipId = "membership-001",
      tenantId = "tenant-001",
      scopes = listOf("access-context.resolve"),
      expected = IamErrorCode.ACCESS_CONTEXT_UNAVAILABLE,
    )
  }

  private fun seedBaseEscaliaCatalog() {
    tester.givenCatalog(
      ProductPermissionCatalog(
        productId = "escalia",
        rulesByPermission =
          mapOf(
            "reports-export" to
              PermissionCommercialRule(
                permission = "reports-export",
                requiredEntitlements = setOf(EntitlementRequirement("pro-plan", EntitlementKind.PLAN)),
              ),
          ),
      ),
    )
  }
}
