package com.tisseria.iam.tester

import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.model.ActiveMembership
import com.tisseria.iam.domain.model.ProductIdentityMapping
import com.tisseria.iam.domain.model.ProductPermissionCatalog
import com.tisseria.iam.domain.model.TenantEntitlement
import com.tisseria.iam.testutil.fluent.EffectiveAccessTesterResult
import java.time.Duration
import java.time.Instant

interface EffectiveAccessTester {
  fun clear()

  fun now(): Instant

  fun advanceClock(duration: Duration)

  fun givenIdentityMapping(mapping: ProductIdentityMapping)

  fun givenMembership(membership: ActiveMembership)

  fun givenRolePermissions(productId: String, role: String, permissions: Set<String>)

  fun givenCatalog(catalog: ProductPermissionCatalog)

  fun givenEntitlements(productId: String, tenantId: String, entitlements: List<TenantEntitlement>)

  fun givenUserCompromised(identifier: String)

  fun givenEntitlementStoreUnavailable()

  fun resolveAsHuman(
    clientId: String,
    subject: String,
    tenantId: String,
    tokenExpiresAt: Instant? = null,
  ): EffectiveAccessTesterResult

  fun resolveAsMachine(
    clientId: String,
    targetMembershipId: String,
    tenantId: String,
    scopes: List<String> = listOf("access-context.resolve"),
  ): EffectiveAccessTesterResult

  fun assertHumanCallFails(
    clientId: String,
    subject: String,
    tenantId: String,
    expected: IamErrorCode,
    tokenExpiresAt: Instant? = null,
  )

  fun assertMachineCallFails(
    clientId: String,
    targetMembershipId: String,
    tenantId: String,
    scopes: List<String>,
    expected: IamErrorCode,
  )
}
