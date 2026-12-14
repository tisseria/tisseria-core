package com.tisseria.iam.tester.unit

import com.tisseria.iam.application.workflow.AccountAccessGuard
import com.tisseria.iam.application.workflow.ProductRoleService
import com.tisseria.iam.application.workflow.ResolveEffectiveAccessService
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.CatalogPermission
import com.tisseria.iam.domain.model.CatalogSnapshot
import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.domain.model.MembershipOrigin
import com.tisseria.iam.domain.model.MembershipState
import com.tisseria.iam.domain.model.ProductIdentityMapping
import com.tisseria.iam.domain.model.ProductPermissionCatalog
import com.tisseria.iam.domain.model.UserTokenClaims
import com.tisseria.iam.domain.service.EffectiveAccessCalculator
import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi
import com.tisseria.iam.domain.spi.InvalidationIdGeneratorSpi
import com.tisseria.iam.domain.spi.MachineClientProductRegistrySpi
import com.tisseria.iam.infra.secondary.inmemory.DirectMembershipUnitOfWork
import com.tisseria.iam.infra.secondary.inmemory.InMemoryAccessInvalidationOutbox
import com.tisseria.iam.infra.secondary.inmemory.InMemoryCatalogSnapshotStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryEntitlementStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryMembershipStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryPermissionCatalogStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryProductIdentityMappingStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryRolePermissionStore
import com.tisseria.iam.infra.secondary.session.InMemoryAccountSecurityStateStore
import com.tisseria.iam.testutil.MembershipPermissionFixtures
import com.tisseria.securitycatalog.permissions.TisseriaPermissions
import com.tisseria.iam.tester.ProductRoleTester
import com.tisseria.iam.testutil.fluent.ProductRoleTesterResult
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy

class ProductRoleUnitTester : ProductRoleTester {
  private val humanRegistry =
    object : HumanClientProductRegistrySpi {
      override fun productCodeForHumanClient(clientId: String): String? =
        if (clientId.trim() == CLIENT) "escalia" else null

      override fun registeredHumanClientIds(): Set<String> = setOf(CLIENT)

      override fun humanClientIdForProduct(productCode: String): String? =
        if (productCode.trim() == "escalia") CLIENT else null
    }
  private val machineRegistry =
    object : MachineClientProductRegistrySpi {
      override fun productCodeForMachineClient(clientId: String): String? = null

      override fun machineClientIdForProduct(productCode: String): String? = null

      override fun registeredMachineClientIds(): Set<String> = emptySet()
    }
  private val identities = InMemoryProductIdentityMappingStore()
  private val memberships = InMemoryMembershipStore()
  private val roles = InMemoryRolePermissionStore()
  private val snapshots = InMemoryCatalogSnapshotStore()
  private val catalogs = InMemoryPermissionCatalogStore()
  private val invalidations = InMemoryAccessInvalidationOutbox()
  private var invalidationSequence = 0
  private val clock = Clock.fixed(Instant.parse("2026-12-04T12:00:00Z"), ZoneOffset.UTC)
  private val service =
    ProductRoleService(
      humanClients = humanRegistry,
      machineClients = machineRegistry,
      identities = identities,
      roles = roles,
      memberships = memberships,
      catalog = snapshots,
      unitOfWork = DirectMembershipUnitOfWork(),
      invalidations = invalidations,
      invalidationIds = InvalidationIdGeneratorSpi { "inv-${++invalidationSequence}" },
      clock = clock,
    )
  private val access =
    ResolveEffectiveAccessService(
      humanClientRegistry = humanRegistry,
      machineClientRegistry = machineRegistry,
      memberships = memberships,
      rolePermissions = roles,
      catalog = catalogs,
      entitlements = InMemoryEntitlementStore(),
      accessGuard = AccountAccessGuard(InMemoryAccountSecurityStateStore()),
      calculator = EffectiveAccessCalculator(),
      clock = clock,
    )

  override fun clear() {
    identities.clear()
    memberships.clear()
    roles.clear()
    snapshots.clear()
    catalogs.clear()
    invalidations.clear()
    invalidationSequence = 0
  }

  override fun givenIdentity(subject: String, userId: String) {
    identities.register(ProductIdentityMapping("escalia", subject, userId))
  }

  override fun givenCatalog(version: String, permissions: Map<String, String?>) {
    snapshots.put(
      CatalogSnapshot(
        productId = "escalia",
        version = version,
        permissions = permissions.map { (code, feature) -> CatalogPermission(code, feature) },
      ),
    )
  }

  override fun givenGovernor() {
    roles.put(
      "escalia",
      "OWNER",
      MembershipPermissionFixtures.ALL + setOf(TisseriaPermissions.ROLES_READ, TisseriaPermissions.ROLES_CREATE, TisseriaPermissions.ROLES_EDIT),
      principal = true,
    )
    catalogs.put(ProductPermissionCatalog("escalia", emptyMap()))
    givenHolder("tenant-north", "sub-ada", setOf("OWNER"))
  }

  override fun givenHolder(tenantId: String, userId: String, roleCodes: Set<String>, active: Boolean) {
    val externalId = if (userId == "user-ada") "sub-ada" else userId
    memberships.save(
      Membership(
        membershipId = "mbr-$tenantId-$externalId",
        productId = "escalia",
        tenantId = tenantId,
        externalId = externalId,
        roles = roleCodes,
        state = if (active) MembershipState.ACTIVE else MembershipState.SUSPENDED,
        origin = MembershipOrigin.GRANTED,
        securityIdentifiers = setOf(externalId),
      ),
    )
  }

  override fun create(code: String, name: String, permissions: List<String>, description: String): ProductRoleTesterResult =
    ProductRoleTesterResult(service.create(claims(), code, name, description, permissions))

  override fun replace(code: String, name: String, permissions: List<String>, description: String): ProductRoleTesterResult =
    ProductRoleTesterResult(service.replace(claims(), code, name, description, permissions))

  override fun read(code: String): ProductRoleTesterResult = ProductRoleTesterResult(service.get(claims(), code))

  override fun assertCreateFails(code: String, name: String, permissions: List<String>, error: IamErrorCode) {
    assertThatThrownBy { service.create(claims(), code, name, "", permissions) }
      .isInstanceOf(IamException::class.java)
      .extracting { (it as IamException).code }
      .isEqualTo(error)
  }

  override fun assertReplaceFails(code: String, name: String, permissions: List<String>, error: IamErrorCode) {
    assertThatThrownBy { service.replace(claims(), code, name, "", permissions) }
      .isInstanceOf(IamException::class.java)
      .extracting { (it as IamException).code }
      .isEqualTo(error)
  }

  override fun assertInvalidated(tenantId: String, userId: String) {
    val membershipId = memberships.findByExternalId("escalia", tenantId, if (userId == "user-ada") "sub-ada" else userId)!!.membershipId
    assertThat(invalidations.recorded("escalia", tenantId, membershipId).map { it.reason })
      .containsExactly("ROLE_DEFINITION_CHANGED")
  }

  override fun assertNotInvalidated(tenantId: String, userId: String) {
    val membershipId = memberships.findByExternalId("escalia", tenantId, if (userId == "user-ada") "sub-ada" else userId)!!.membershipId
    assertThat(invalidations.recorded("escalia", tenantId, membershipId)).isEmpty()
  }

  override fun assertHolderStillHas(tenantId: String, userId: String, roleCode: String) {
    val externalId = if (userId == "user-ada") "sub-ada" else userId
    assertThat(memberships.findByExternalId("escalia", tenantId, externalId)!!.roles).contains(roleCode)
  }

  override fun assertRestricted(permission: String) {
    val context = access.resolveForHuman(claims(), "tenant-north")
    assertThat(context.restrictedPermissions.map { it.permission }).contains(permission)
    assertThat(context.effectivePermissions).doesNotContain(permission)
  }

  private fun claims() =
    UserTokenClaims(
      subject = "sub-ada",
      preferredUsername = null,
      email = null,
      username = null,
      tokenUse = "access",
      clientId = CLIENT,
    )

  companion object {
    private const val CLIENT = "escalia-human-client-01"
  }
}
