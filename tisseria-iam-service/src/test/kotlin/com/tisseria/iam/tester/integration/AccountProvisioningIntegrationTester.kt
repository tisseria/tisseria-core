package com.tisseria.iam.tester.integration

import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.model.MembershipOrigin
import com.tisseria.iam.domain.model.ProvisionedAccount
import com.tisseria.iam.generated.model.ProvisionedAccountResponse
import com.tisseria.iam.infra.secondary.inmemory.InMemoryAccountReferenceStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryMembershipStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryProductIdentityMappingStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryRolePermissionStore
import com.tisseria.iam.infra.secondary.inmemory.ScriptedIdentityProvider
import com.tisseria.iam.infra.security.CognitoJwtClaims
import com.tisseria.iam.infra.security.MembershipPermissions
import com.tisseria.iam.tester.AccountProvisioningTester
import com.tisseria.iam.testutil.fluent.ProvisionedAccountTesterResult
import org.assertj.core.api.Assertions.assertThat
import org.springframework.http.MediaType
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt
import org.springframework.stereotype.Component
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import tools.jackson.databind.ObjectMapper

@Component
class AccountProvisioningIntegrationTester(
  private val mockMvc: MockMvc,
  private val objectMapper: ObjectMapper,
  private val identities: ScriptedIdentityProvider,
  private val mappings: InMemoryProductIdentityMappingStore,
  private val memberships: InMemoryMembershipStore,
  private val roles: InMemoryRolePermissionStore,
  private val references: InMemoryAccountReferenceStore,
) : AccountProvisioningTester {

  override fun clear() {
    identities.reset()
    mappings.clear()
    memberships.clear()
    roles.clear()
    references.clear()
  }

  override fun givenPrincipal(productId: String) {
    roles.put(productId, "OWNER", MembershipPermissions.ALL, principal = true)
  }

  override fun provision(
    clientId: String,
    scope: String,
    consumerReference: String,
    email: String,
  ): ProvisionedAccountTesterResult {
    val account = read(call(clientId, scope, consumerReference, email).andExpect(status().isOk).andReturn().response.contentAsString)
    val stored = memberships.find(account.productId, account.tenantId, account.userId)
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
    val error = runCatching { call(clientId, scope, consumerReference, email).andReturn() }.exceptionOrNull()
    assertThat(error).isNotNull
    assertThat(error!!.message).contains("Membership store unavailable")
    assertThat(references.find("escalia", consumerReference)).isNotNull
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
    call(clientId, scope, consumerReference, email)
      .andExpect(status().isForbidden)
      .andExpect(jsonPath("$.code").value(expected.name))
  }

  private fun call(clientId: String, scope: String, consumerReference: String, email: String) =
    mockMvc.perform(
      post("/api/v1/provisioning")
        .contentType(MediaType.APPLICATION_JSON)
        .accept(MediaType.APPLICATION_JSON)
        .content(
          """{"username":"$email","email":"$email","password":"chosen-by-marie","consumerReference":"$consumerReference"}""",
        )
        .with(token(clientId, scope)),
    )

  private fun read(body: String): ProvisionedAccount {
    val dto = objectMapper.readValue(body, ProvisionedAccountResponse::class.java)
    return ProvisionedAccount(
      productId = "escalia",
      userId = dto.userId,
      tenantId = dto.tenantId,
      membershipId = dto.membershipId,
      subject = "",
      consumerReference = "",
      role = dto.role,
      origin = MembershipOrigin.valueOf(dto.origin.name),
    )
  }

  private fun token(clientId: String, scope: String) =
    jwt().jwt { token ->
      token.subject("machine-subject")
        .claim(CognitoJwtClaims.TOKEN_USE, "access")
        .claim(CognitoJwtClaims.CLIENT_ID, clientId)
        .claim(CognitoJwtClaims.SCOPE, scope)
    }
}
