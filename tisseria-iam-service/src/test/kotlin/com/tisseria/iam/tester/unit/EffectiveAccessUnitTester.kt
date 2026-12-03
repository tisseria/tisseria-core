package com.tisseria.iam.tester.unit

import com.tisseria.iam.application.workflow.AccountAccessGuard
import com.tisseria.iam.application.workflow.ResolveEffectiveAccessService
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.ActiveMembership
import com.tisseria.iam.domain.model.ProductIdentityMapping
import com.tisseria.iam.domain.model.ProductPermissionCatalog
import com.tisseria.iam.domain.model.TenantEntitlement
import com.tisseria.iam.domain.model.UserTokenClaims
import com.tisseria.iam.domain.service.EffectiveAccessCalculator
import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MachineClientProductRegistrySpi
import com.tisseria.iam.infra.secondary.inmemory.InMemoryEntitlementStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryMembershipStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryPermissionCatalogStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryProductIdentityMappingStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryRolePermissionStore
import com.tisseria.iam.infra.secondary.session.InMemoryAccountSecurityStateStore
import com.tisseria.iam.tester.EffectiveAccessTester
import com.tisseria.iam.testutil.MutableClock
import com.tisseria.iam.testutil.fluent.EffectiveAccessTesterResult
import java.time.Duration
import java.time.Instant
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy

class EffectiveAccessUnitTester : EffectiveAccessTester {

  private val clock = MutableClock(MutableClock.START)
  private val humanClients =
    mapOf(
      "6e2bvc08qgssveafoh8mpgkaqa" to "tisseria",
      "escalia-human-client-01" to "escalia",
    )
  private val machineClients =
    mapOf(
      "2hppfq6s3otnsknahm74e0uric" to "tisseria",
      "escalia-machine-client-01" to "escalia",
    )

  private val humanRegistry =
    object : HumanClientProductRegistrySpi {
      override fun productCodeForHumanClient(clientId: String): String? = humanClients[clientId.trim()]

      override fun registeredHumanClientIds(): Set<String> = humanClients.keys

      override fun humanClientIdForProduct(productCode: String): String? =
        humanClients.entries.firstOrNull { it.value == productCode.trim() }?.key
    }

  private val machineRegistry =
    object : MachineClientProductRegistrySpi {
      override fun productCodeForMachineClient(clientId: String): String? = machineClients[clientId.trim()]

      override fun machineClientIdForProduct(productCode: String): String? =
        machineClients.entries.firstOrNull { it.value == productCode.trim() }?.key

      override fun registeredMachineClientIds(): Set<String> = machineClients.keys
    }

  private val identityStore = InMemoryProductIdentityMappingStore()
  private val membershipStore = InMemoryMembershipStore()
  private val rolePermissionStore = InMemoryRolePermissionStore()
  private val catalogStore = InMemoryPermissionCatalogStore()
  private val entitlementStore = InMemoryEntitlementStore()
  private val securityState = InMemoryAccountSecurityStateStore()
  private val accessGuard = AccountAccessGuard(securityState)

  private val service =
    ResolveEffectiveAccessService(
      humanClientRegistry = humanRegistry,
      machineClientRegistry = machineRegistry,
      identityMappings = identityStore,
      memberships = membershipStore,
      rolePermissions = rolePermissionStore,
      catalog = catalogStore,
      entitlements = entitlementStore,
      accessGuard = accessGuard,
      calculator = EffectiveAccessCalculator(),
      clock = clock,
    )

  override fun clear() {
    clock.reset()
    identityStore.clear()
    membershipStore.clear()
    rolePermissionStore.clear()
    catalogStore.clear()
    entitlementStore.clear()
    securityState.clear()
  }

  override fun now(): Instant = clock.instant()

  override fun advanceClock(duration: Duration) {
    clock.advance(duration)
  }

  override fun givenIdentityMapping(mapping: ProductIdentityMapping) {
    identityStore.register(mapping)
  }

  override fun givenMembership(membership: ActiveMembership) {
    membershipStore.put(membership)
  }

  override fun givenRolePermissions(productId: String, role: String, permissions: Set<String>) {
    rolePermissionStore.put(productId, role, permissions)
  }

  override fun givenCatalog(catalog: ProductPermissionCatalog) {
    catalogStore.put(catalog)
  }

  override fun givenEntitlements(productId: String, tenantId: String, entitlements: List<TenantEntitlement>) {
    entitlementStore.put(productId, tenantId, entitlements)
  }

  override fun givenUserCompromised(identifier: String) {
    securityState.markCompromised(identifier, clock.instant())
  }

  override fun givenEntitlementStoreUnavailable() {
    entitlementStore.unavailable = true
  }

  override fun resolveAsHuman(
    clientId: String,
    subject: String,
    tenantId: String,
    tokenExpiresAt: Instant?,
  ): EffectiveAccessTesterResult =
    EffectiveAccessTesterResult(
      service.resolveForHuman(humanClaims(clientId, subject, tokenExpiresAt), tenantId),
    )

  override fun resolveAsMachine(
    clientId: String,
    targetUserId: String,
    tenantId: String,
    scopes: List<String>,
  ): EffectiveAccessTesterResult =
    EffectiveAccessTesterResult(
      service.resolveForMachine(machineClaims(clientId, scopes), targetUserId, tenantId),
    )

  override fun assertHumanCallFails(
    clientId: String,
    subject: String,
    tenantId: String,
    expected: IamErrorCode,
    tokenExpiresAt: Instant?,
  ) {
    assertThatThrownBy { service.resolveForHuman(humanClaims(clientId, subject, tokenExpiresAt), tenantId) }
      .isInstanceOf(IamException::class.java)
      .satisfies({ ex -> assertThat((ex as IamException).code).isEqualTo(expected) })
  }

  override fun assertMachineCallFails(
    clientId: String,
    targetUserId: String,
    tenantId: String,
    scopes: List<String>,
    expected: IamErrorCode,
  ) {
    assertThatThrownBy { service.resolveForMachine(machineClaims(clientId, scopes), targetUserId, tenantId) }
      .isInstanceOf(IamException::class.java)
      .satisfies({ ex -> assertThat((ex as IamException).code).isEqualTo(expected) })
  }

  private fun humanClaims(clientId: String, subject: String, expiresAt: Instant?): UserTokenClaims =
    UserTokenClaims(
      subject = subject,
      preferredUsername = null,
      email = null,
      username = null,
      tokenUse = "access",
      clientId = clientId,
      issuedAt = clock.instant().minusSeconds(5),
      expiresAt = expiresAt ?: clock.instant().plusSeconds(3600),
    )

  private fun machineClaims(clientId: String, scopes: List<String>): UserTokenClaims =
    UserTokenClaims(
      subject = "machine-caller",
      preferredUsername = null,
      email = null,
      username = null,
      tokenUse = "access",
      clientId = clientId,
      scopes = scopes,
      issuedAt = clock.instant().minusSeconds(5),
      expiresAt = clock.instant().plusSeconds(3600),
    )
}
