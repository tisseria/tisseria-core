package com.tisseria.iam.tester.unit

import com.tisseria.iam.application.workflow.AccountProvisioningService
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.HumanLoginClientConfig
import com.tisseria.iam.domain.model.MembershipOrigin
import com.tisseria.iam.domain.model.PublicRecordCode
import com.tisseria.iam.domain.model.UserTokenClaims
import com.tisseria.iam.domain.spi.AccountIdGeneratorSpi
import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi
import com.tisseria.iam.domain.spi.HumanLoginClientRegistrySpi
import com.tisseria.iam.domain.spi.MachineClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MembershipIdGeneratorSpi
import com.tisseria.iam.infra.secondary.inmemory.InMemoryAccountReferenceStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryMembershipStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryProductIdentityMappingStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryRolePermissionStore
import com.tisseria.iam.infra.secondary.inmemory.ScriptedIdentityProvider
import com.tisseria.iam.testutil.MembershipPermissionFixtures
import com.tisseria.iam.tester.AccountProvisioningTester
import com.tisseria.iam.testutil.fluent.ProvisionedAccountTesterResult
import org.assertj.core.api.Assertions.assertThat

class AccountProvisioningUnitTester : AccountProvisioningTester {
  private val identities = ScriptedIdentityProvider()
  private val mappings = InMemoryProductIdentityMappingStore()
  private val memberships = InMemoryMembershipStore()
  private val roles = InMemoryRolePermissionStore()
  private val references = InMemoryAccountReferenceStore()
  private var sequence = 0
  private val ids =
    object : AccountIdGeneratorSpi {
      override fun nextUserId(): String = "usr-${++sequence}"

      override fun nextTenantId(): String = PublicRecordCode.fromIndex('T', ++sequence)
    }
  private val service =
    AccountProvisioningService(
      humanClients = humans,
      machineClients = machines,
      loginClients = logins,
      identities = identities,
      identityMappings = mappings,
      memberships = memberships,
      roles = roles,
      references = references,
      accountIds = ids,
      membershipIds = MembershipIdGeneratorSpi { PublicRecordCode.fromIndex('M', ++sequence) },
    )

  override fun clear() {
    identities.reset()
    mappings.clear()
    memberships.clear()
    roles.clear()
    references.clear()
    sequence = 0
  }

  override fun givenPrincipal(productId: String) {
    roles.put(productId, "OWNER", MembershipPermissionFixtures.ALL, principal = true)
  }

  override fun provision(
    clientId: String,
    scope: String,
    consumerReference: String,
    email: String,
  ): ProvisionedAccountTesterResult {
    val account = service.open(claims(clientId, scope), email, email, "chosen-by-marie", consumerReference)
    val stored = memberships.findByExternalId(account.productId, account.tenantId, account.subject)
    assertThat(stored).isNotNull
    assertThat(stored!!.origin).isEqualTo(MembershipOrigin.ACCOUNT_OPENING)
    return ProvisionedAccountTesterResult(account)
  }

  override fun failNextMembershipSave() {
    memberships.failNextSave = true
  }

  override fun assertInterrupted(
    clientId: String,
    scope: String,
    consumerReference: String,
    email: String,
  ) {
    val error =
      runCatching {
        service.open(claims(clientId, scope), email, email, "chosen-by-marie", consumerReference)
      }.exceptionOrNull()
    assertThat(error).isInstanceOf(IllegalStateException::class.java)
  }

  override fun assertSingleIdentity() {
    assertThat(identities.openedIdentities).isEqualTo(1)
  }

  override fun assertFails(
    clientId: String,
    scope: String,
    consumerReference: String,
    email: String,
    expected: IamErrorCode,
  ) {
    val error =
      runCatching {
        service.open(claims(clientId, scope), email, email, "chosen-by-marie", consumerReference)
      }.exceptionOrNull()
    assertThat(error).isInstanceOf(IamException::class.java)
    assertThat((error as IamException).code).isEqualTo(expected)
  }

  private fun claims(clientId: String, scope: String) =
    UserTokenClaims(
      subject = "machine-subject",
      preferredUsername = null,
      email = null,
      username = null,
      tokenUse = "access",
      clientId = clientId,
      scopes = listOf(scope),
    )

  companion object {
    private val humans =
      object : HumanClientProductRegistrySpi {
        override fun productCodeForHumanClient(clientId: String): String? =
          if (clientId == "escalia-human-client-01") "escalia" else null

        override fun registeredHumanClientIds(): Set<String> = setOf("escalia-human-client-01")

        override fun humanClientIdForProduct(productCode: String): String? =
          if (productCode == "escalia") "escalia-human-client-01" else null
      }
    private val machines =
      object : MachineClientProductRegistrySpi {
        override fun productCodeForMachineClient(clientId: String): String? =
          if (clientId == "escalia-machine-client-01") "escalia" else null

        override fun machineClientIdForProduct(productCode: String): String? =
          if (productCode == "escalia") "escalia-machine-client-01" else null

        override fun registeredMachineClientIds(): Set<String> = setOf("escalia-machine-client-01")
      }
    private val logins =
      object : HumanLoginClientRegistrySpi {
        override fun loginClientForProduct(productCode: String): HumanLoginClientConfig? =
          if (productCode == "escalia") HumanLoginClientConfig("pool", "escalia-human-client-01", "secret") else null
      }
  }
}
