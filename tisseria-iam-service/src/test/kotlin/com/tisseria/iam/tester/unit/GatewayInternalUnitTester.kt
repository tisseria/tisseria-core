package com.tisseria.iam.tester.unit

import com.tisseria.iam.application.workflow.GatewayInternalService
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.domain.model.MembershipOrigin
import com.tisseria.iam.domain.model.MembershipState
import com.tisseria.iam.domain.model.ProductIdentityMapping
import com.tisseria.iam.domain.model.UserTokenClaims
import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MachineClientProductRegistrySpi
import com.tisseria.iam.infra.secondary.inmemory.InMemoryMembershipStore
import com.tisseria.iam.tester.GatewayInternalTester
import com.tisseria.iam.testutil.fluent.ClientRegistryTesterResult
import com.tisseria.iam.testutil.fluent.ResolvedIdentityTesterResult
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy

class GatewayInternalUnitTester : GatewayInternalTester {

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

  private val memberships = InMemoryMembershipStore()

  private val service =
    GatewayInternalService(
      humanClientRegistry = humanRegistry,
      machineClientRegistry = machineRegistry,
      memberships = memberships,
    )

  override fun clear() {
    memberships.clear()
  }

  override fun givenIdentityMapping(mapping: ProductIdentityMapping) {
    if (mapping.active) {
      memberships.save(
        Membership(
          membershipId = mapping.membershipId,
          productId = mapping.productId,
          tenantId = "tenant-resolve",
          externalId = mapping.subject,
          roles = setOf("OWNER"),
          state = MembershipState.ACTIVE,
          origin = MembershipOrigin.GRANTED,
        ),
      )
    } else {
      memberships.save(
        Membership(
          membershipId = mapping.membershipId,
          productId = mapping.productId,
          tenantId = "tenant-resolve",
          externalId = mapping.subject,
          roles = setOf("OWNER"),
          state = MembershipState.SUSPENDED,
          origin = MembershipOrigin.GRANTED,
        ),
      )
    }
  }

  override fun listClientsAsGateway(): ClientRegistryTesterResult =
    ClientRegistryTesterResult(service.listRegisteredClients(gatewayMachineClaims()))

  override fun resolveIdentityAsGateway(productId: String, subject: String): ResolvedIdentityTesterResult =
    ResolvedIdentityTesterResult(service.resolveIdentity(gatewayMachineClaims(), productId, subject))

  override fun assertListClientsRejectedAsHuman(expected: IamErrorCode) {
    assertThatThrownBy { service.listRegisteredClients(humanClaims()) }
      .isInstanceOf(IamException::class.java)
      .extracting("code")
      .isEqualTo(expected)
  }

  override fun assertListClientsRejectedWithoutScope(expected: IamErrorCode) {
    assertThatThrownBy { service.listRegisteredClients(gatewayMachineClaims(scopes = listOf("tisseria-iam/authentication"))) }
      .isInstanceOf(IamException::class.java)
      .extracting("code")
      .isEqualTo(expected)
  }

  override fun assertResolveIdentityFails(productId: String, subject: String, expected: IamErrorCode) {
    assertThatThrownBy { service.resolveIdentity(gatewayMachineClaims(), productId, subject) }
      .isInstanceOf(IamException::class.java)
      .satisfies({ ex -> assertThat((ex as IamException).code).isEqualTo(expected) })
  }

  private fun gatewayMachineClaims(
    scopes: List<String> = listOf(GatewayInternalService.DEFAULT_REQUIRED_SCOPE),
  ): UserTokenClaims =
    UserTokenClaims(
      subject = "gateway-workload",
      preferredUsername = null,
      email = null,
      username = null,
      tokenUse = "access",
      clientId = "2hppfq6s3otnsknahm74e0uric",
      scopes = scopes,
    )

  private fun humanClaims(): UserTokenClaims =
    UserTokenClaims(
      subject = "human-sub-01",
      preferredUsername = "alice@tisseria.example",
      email = "alice@tisseria.example",
      username = "alice",
      tokenUse = "access",
      clientId = "6e2bvc08qgssveafoh8mpgkaqa",
    )
}