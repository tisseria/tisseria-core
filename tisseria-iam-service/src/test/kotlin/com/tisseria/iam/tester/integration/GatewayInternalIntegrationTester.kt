package com.tisseria.iam.tester.integration

import com.tisseria.iam.application.workflow.GatewayInternalService
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.model.CallerType
import com.tisseria.iam.domain.model.ProductIdentityMapping
import com.tisseria.iam.domain.model.RegisteredClient
import com.tisseria.iam.generated.model.InternalClientRegistryResponse
import com.tisseria.iam.generated.model.RegisteredClientResponse
import com.tisseria.iam.generated.model.ResolvedInternalIdentityResponse
import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.domain.model.MembershipOrigin
import com.tisseria.iam.domain.model.MembershipState
import com.tisseria.iam.infra.secondary.inmemory.InMemoryMembershipStore
import com.tisseria.iam.infra.security.CognitoJwtClaims
import com.tisseria.iam.tester.GatewayInternalTester
import com.tisseria.iam.testutil.fluent.ClientRegistryTesterResult
import com.tisseria.iam.testutil.fluent.ResolvedIdentityTesterResult
import org.assertj.core.api.Assertions.assertThat
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt
import org.springframework.stereotype.Component
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import tools.jackson.databind.ObjectMapper

@Component
class GatewayInternalIntegrationTester(
  private val mockMvc: MockMvc,
  private val objectMapper: ObjectMapper,
  private val memberships: InMemoryMembershipStore,
) : GatewayInternalTester {

  override fun clear() {
    memberships.clear()
  }

  override fun givenIdentityMapping(mapping: ProductIdentityMapping) {
    memberships.save(
      Membership(
        membershipId = mapping.membershipId,
        productId = mapping.productId,
        tenantId = "tenant-resolve",
        externalId = mapping.subject,
        roles = setOf("OWNER"),
        state = if (mapping.active) MembershipState.ACTIVE else MembershipState.SUSPENDED,
        origin = MembershipOrigin.GRANTED,
      ),
    )
  }

  override fun listClientsAsGateway(): ClientRegistryTesterResult {
    val body =
      mockMvc
        .perform(
          get("/internal/v1/clients")
            .accept("application/json")
            .with(machineJwt(GatewayInternalService.DEFAULT_REQUIRED_SCOPE)),
        )
        .andExpect(status().isOk)
        .andReturn()
        .response
        .contentAsString
    assertThat(body).doesNotContain("secret")
    val dto = objectMapper.readValue(body, InternalClientRegistryResponse::class.java)
    return ClientRegistryTesterResult(
      dto.clients.map { item ->
        RegisteredClient(
          clientId = item.clientId,
          productId = item.productId,
          callerType =
            when (item.callerType) {
              RegisteredClientResponse.CallerType.H2M -> CallerType.H2M
              RegisteredClientResponse.CallerType.M2M -> CallerType.M2M
            },
        )
      },
    )
  }

  override fun resolveIdentityAsGateway(productId: String, subject: String): ResolvedIdentityTesterResult {
    val body =
      mockMvc
        .perform(
          get("/internal/v1/identities/resolve")
            .param("productId", productId)
            .param("subject", subject)
            .accept("application/json")
            .with(machineJwt(GatewayInternalService.DEFAULT_REQUIRED_SCOPE)),
        )
        .andExpect(status().isOk)
        .andReturn()
        .response
        .contentAsString
    val dto = objectMapper.readValue(body, ResolvedInternalIdentityResponse::class.java)
    return ResolvedIdentityTesterResult(
      ProductIdentityMapping(
        productId = dto.productId,
        subject = dto.subject,
        membershipId = dto.membershipId,
        tenantId = dto.tenantId,
      ),
    )
  }

  override fun assertListClientsRejectedAsHuman(expected: IamErrorCode) {
    mockMvc
      .perform(
        get("/internal/v1/clients")
          .accept("application/json")
          .with(humanJwt()),
      )
      .andExpect(status().isForbidden)
      .andExpect(jsonPath("$.code").value(expected.name))
  }

  override fun assertListClientsRejectedWithoutScope(expected: IamErrorCode) {
    mockMvc
      .perform(
        get("/internal/v1/clients")
          .accept("application/json")
          .with(machineJwt("tisseria-iam/authentication")),
      )
      .andExpect(status().isForbidden)
      .andExpect(jsonPath("$.code").value(expected.name))
  }

  override fun assertResolveIdentityFails(productId: String, subject: String, expected: IamErrorCode) {
    val expectedStatus =
      when (expected) {
        IamErrorCode.INVALID_REQUEST -> status().isBadRequest
        IamErrorCode.IDENTITY_NOT_FOUND -> status().isNotFound
        else -> status().isForbidden
      }
    mockMvc
      .perform(
        get("/internal/v1/identities/resolve")
          .param("productId", productId)
          .param("subject", subject)
          .accept("application/json")
          .with(machineJwt(GatewayInternalService.DEFAULT_REQUIRED_SCOPE)),
      )
      .andExpect(expectedStatus)
      .andExpect(jsonPath("$.code").value(expected.name))
  }

  private fun machineJwt(scope: String) =
    jwt().jwt { token ->
      token
        .subject("gateway-workload")
        .claim(CognitoJwtClaims.TOKEN_USE, "access")
        .claim(CognitoJwtClaims.CLIENT_ID, "2hppfq6s3otnsknahm74e0uric")
        .claim(CognitoJwtClaims.SCOPE, scope)
    }

  private fun humanJwt() =
    jwt().jwt { token ->
      token
        .subject("human-sub-01")
        .claim(CognitoJwtClaims.TOKEN_USE, "access")
        .claim(CognitoJwtClaims.CLIENT_ID, "6e2bvc08qgssveafoh8mpgkaqa")
    }
}
