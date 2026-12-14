package com.tisseria.iam.tester.unit

import com.tisseria.iam.application.workflow.MembershipService
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.ProductIdentityMapping
import com.tisseria.iam.domain.model.PublicRecordCode
import com.tisseria.iam.domain.model.UserTokenClaims
import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi
import com.tisseria.iam.domain.spi.InvalidationIdGeneratorSpi
import com.tisseria.iam.domain.spi.MachineClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MembershipIdGeneratorSpi
import com.tisseria.iam.infra.secondary.inmemory.DirectMembershipUnitOfWork
import com.tisseria.iam.infra.secondary.inmemory.InMemoryAccessInvalidationOutbox
import com.tisseria.iam.infra.secondary.inmemory.InMemoryMembershipStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryPersonStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryProductIdentityMappingStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryRolePermissionStore
import com.tisseria.iam.tester.MembershipTester
import com.tisseria.iam.testutil.fluent.MembershipListTesterResult
import com.tisseria.iam.testutil.fluent.MembershipTesterResult
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy

class MembershipUnitTester : MembershipTester {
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
  private val identities = InMemoryProductIdentityMappingStore()
  private val memberships = InMemoryMembershipStore()
  private val roles = InMemoryRolePermissionStore()
  private val invalidations = InMemoryAccessInvalidationOutbox()
  private var sequence = 0
  private var invalidationSequence = 0
  private val service =
    MembershipService(
      humanClients = humanRegistry,
      machineClients = machineRegistry,
      identities = identities,
      memberships = memberships,
      roles = roles,
      ids = MembershipIdGeneratorSpi { PublicRecordCode.fromIndex('M', ++sequence) },
      unitOfWork = DirectMembershipUnitOfWork(),
      invalidations = invalidations,
      invalidationIds = InvalidationIdGeneratorSpi { "inv-${++invalidationSequence}" },
      clock = Clock.fixed(Instant.parse("2026-12-04T12:00:00Z"), ZoneOffset.UTC),
      persons = InMemoryPersonStore(),
    )

  override fun clear() {
    identities.clear()
    memberships.clear()
    roles.clear()
    invalidations.clear()
    sequence = 0
    invalidationSequence = 0
  }

  override fun givenKnownRole(
    productId: String,
    role: String,
    permissions: Set<String>,
    principal: Boolean,
  ) {
    roles.put(productId, role, permissions, principal)
  }

  override fun givenIdentity(mapping: ProductIdentityMapping) {
    identities.register(mapping)
  }

  override fun create(
    clientId: String,
    subject: String,
    tenantId: String,
    userId: String,
    roles: Set<String>,
  ): MembershipTesterResult =
    MembershipTesterResult(service.create(claims(clientId, subject), tenantId, userId, roles))

  override fun list(clientId: String, subject: String, tenantId: String): MembershipListTesterResult =
    MembershipListTesterResult(service.list(claims(clientId, subject), tenantId))

  override fun get(clientId: String, subject: String, tenantId: String, userId: String): MembershipTesterResult =
    MembershipTesterResult(service.get(claims(clientId, subject), tenantId, resolveMembershipId(clientId, tenantId, userId)))

  override fun suspend(clientId: String, subject: String, tenantId: String, userId: String): MembershipTesterResult =
    MembershipTesterResult(service.suspend(claims(clientId, subject), tenantId, resolveMembershipId(clientId, tenantId, userId)))

  override fun activate(clientId: String, subject: String, tenantId: String, userId: String): MembershipTesterResult =
    MembershipTesterResult(service.activate(claims(clientId, subject), tenantId, resolveMembershipId(clientId, tenantId, userId)))

  override fun remove(clientId: String, subject: String, tenantId: String, userId: String): MembershipTesterResult =
    MembershipTesterResult(service.remove(claims(clientId, subject), tenantId, resolveMembershipId(clientId, tenantId, userId)))

  override fun replaceRoles(
    clientId: String,
    subject: String,
    tenantId: String,
    userId: String,
    roles: Set<String>,
  ): MembershipTesterResult =
    MembershipTesterResult(
      service.replaceRoles(claims(clientId, subject), tenantId, resolveMembershipId(clientId, tenantId, userId), roles),
    )

  override fun assertCreateFails(
    clientId: String,
    subject: String,
    tenantId: String,
    userId: String,
    roles: Set<String>,
    expected: IamErrorCode,
  ) = assertCode(expected) { service.create(claims(clientId, subject), tenantId, userId, roles) }

  override fun assertSuspendFails(
    clientId: String,
    subject: String,
    tenantId: String,
    userId: String,
    expected: IamErrorCode,
  ) = assertCode(expected) { service.suspend(claims(clientId, subject), tenantId, resolveMembershipId(clientId, tenantId, userId)) }

  override fun assertRemoveFails(
    clientId: String,
    subject: String,
    tenantId: String,
    userId: String,
    expected: IamErrorCode,
  ) = assertCode(expected) { service.remove(claims(clientId, subject), tenantId, resolveMembershipId(clientId, tenantId, userId)) }

  override fun assertReplaceRolesFails(
    clientId: String,
    subject: String,
    tenantId: String,
    userId: String,
    roles: Set<String>,
    expected: IamErrorCode,
  ) =
    assertCode(expected) {
      service.replaceRoles(claims(clientId, subject), tenantId, resolveMembershipId(clientId, tenantId, userId), roles)
    }

  override fun assertGetFails(
    clientId: String,
    subject: String,
    tenantId: String,
    userId: String,
    expected: IamErrorCode,
  ) = assertCode(expected) { service.get(claims(clientId, subject), tenantId, resolveMembershipId(clientId, tenantId, userId)) }

  override fun assertProjection(productId: String, tenantId: String, userId: String, active: Boolean) {
    val projection = memberships.findMembershipByExternalId(productId, tenantId, userId)
    assertThat(projection).isNotNull
    assertThat(projection!!.isFullyActive()).isEqualTo(active)
  }

  override fun assertInvalidations(productId: String, tenantId: String, userId: String, reasons: List<String>) {
    val membershipId = resolveMembershipIdByProduct(productId, tenantId, userId)
    assertThat(invalidations.recorded(productId, tenantId, membershipId).map { it.reason }).containsExactlyElementsOf(reasons)
  }

  override fun assertNoInvalidation(productId: String, tenantId: String, userId: String) {
    val membershipId = resolveMembershipIdByProduct(productId, tenantId, userId)
    assertThat(invalidations.recorded(productId, tenantId, membershipId)).isEmpty()
  }

  private fun resolveMembershipId(clientId: String, tenantId: String, externalId: String): String {
    val productId = humanClients[clientId] ?: error("unknown client")
    return resolveMembershipIdByProduct(productId, tenantId, externalId)
  }

  private fun resolveMembershipIdByProduct(productId: String, tenantId: String, externalId: String): String =
    memberships.findByExternalId(productId, tenantId, externalId)?.membershipId
      ?: error("No membership for $productId/$tenantId/$externalId")

  private fun assertCode(expected: IamErrorCode, call: () -> Unit) {
    assertThatThrownBy { call() }
      .isInstanceOf(IamException::class.java)
      .satisfies({ error -> assertThat((error as IamException).code).isEqualTo(expected) })
  }

  private fun claims(clientId: String, subject: String): UserTokenClaims =
    UserTokenClaims(
      subject = subject,
      preferredUsername = null,
      email = null,
      username = null,
      tokenUse = "access",
      clientId = clientId,
      issuedAt = Instant.parse("2026-01-01T00:00:00Z"),
      expiresAt = Instant.parse("2026-01-01T01:00:00Z"),
    )
}