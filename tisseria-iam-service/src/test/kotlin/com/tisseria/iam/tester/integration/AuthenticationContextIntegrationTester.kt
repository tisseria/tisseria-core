package com.tisseria.iam.tester.integration

import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.generated.model.AuthenticatedUserResponse
import com.tisseria.iam.infra.secondary.inmemory.InMemoryMembershipStore
import com.tisseria.iam.tester.AuthenticationContextHttpTester
import com.tisseria.iam.tester.AuthenticationContextTester
import com.tisseria.iam.testutil.assertion.AuthenticationContextHttpAssertions.expectAuthMeHttpContract
import com.tisseria.iam.testutil.assertion.AuthenticationContextHttpAssertions.expectNoTechnicalSubject
import com.tisseria.iam.testutil.assertion.AuthenticationContextHttpAssertions.expectInvalidTokenUseForbiddenBody
import com.tisseria.iam.testutil.assertion.AuthenticationContextHttpAssertions.expectUnauthorized
import com.tisseria.iam.testutil.assertion.AuthenticationContextHttpAssertions.expectUnknownClientForbiddenBody
import com.tisseria.iam.testutil.assertion.AuthenticationContextHttpAssertions.getAuthMe
import com.tisseria.iam.testutil.fixture.AuthenticationContextFixtures
import com.tisseria.iam.testutil.fluent.AuthenticationContextTesterResult
import com.tisseria.iam.testutil.mapper.AuthenticationContextOpenApiTestMapper.toDomainUser
import com.tisseria.iam.domain.model.UserTokenClaims
import com.tisseria.iam.infra.secondary.session.InMemoryAccountSecurityStateStore
import com.tisseria.iam.infra.secondary.session.InMemoryChallengeSessionStore
import com.tisseria.iam.infra.security.CognitoJwtClaims
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt
import org.springframework.stereotype.Component
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import tools.jackson.databind.ObjectMapper

/**
 * IT : mêmes intentions que [com.tisseria.iam.tester.unit.AuthenticationContextUnitTester],
 * via MockMvc + JWT Spring Security Test (chaîne prod, voir integration-stack.md).
 */
@Component
class AuthenticationContextIntegrationTester(
  private val mockMvc: MockMvc,
  private val objectMapper: ObjectMapper,
  private val securityState: InMemoryAccountSecurityStateStore,
  private val challengeSessions: InMemoryChallengeSessionStore,
  private val memberships: InMemoryMembershipStore,
) : AuthenticationContextTester, AuthenticationContextHttpTester {

  override fun clear() {
    securityState.clear()
    challengeSessions.clear()
    memberships.clear()
  }

  override fun givenMembership(membership: Membership) {
    memberships.save(membership)
  }

  override fun authMe(claims: UserTokenClaims, tenantId: String?): AuthenticationContextTesterResult {
    val request: MockHttpServletRequestBuilder =
      get("/api/v1/auth/me")
        .accept("application/json")
        .with(accessJwt(claims))
    if (!tenantId.isNullOrBlank()) {
      request.header("X-Tisseria-Tenant-Id", tenantId)
    }
    val exchange = mockMvc.perform(request).expectNoTechnicalSubject()
    val body = exchange.andReturn().response.contentAsString
    val openApi = objectMapper.readValue(body, AuthenticatedUserResponse::class.java)
    return AuthenticationContextTesterResult(openApi.toDomainUser())
  }

  override fun getAuthMe(): AuthenticationContextTesterResult {
    val expectedJson = AuthenticationContextFixtures.aliceAuthMeJson()
    val exchange =
      mockMvc
        .perform(
          get("/api/v1/auth/me")
            .accept("application/json")
            .with(aliceAccessJwt()),
        )
        .expectAuthMeHttpContract(expectedJson)
    val body = exchange.andReturn().response.contentAsString
    val openApi = objectMapper.readValue(body, AuthenticatedUserResponse::class.java)
    return AuthenticationContextTesterResult(openApi.toDomainUser())
  }

  override fun resolveAuthMeFromClaims(claims: UserTokenClaims): AuthenticationContextTesterResult =
    error("resolveAuthMeFromClaims is domain-only ; use getAuthMe() in IT")

  override fun assertInvalidTokenUse() {
    mockMvc
      .perform(
        get("/api/v1/auth/me")
          .accept("application/json")
          .with(
            jwt().jwt { token ->
              token
                .subject(AuthenticationContextFixtures.idTokenClaims().subject)
                                .claim(CognitoJwtClaims.TOKEN_USE, "id")
                                .claim(
                                  CognitoJwtClaims.PREFERRED_USERNAME,
                                  AuthenticationContextFixtures.idTokenClaims().preferredUsername!!,
                                )
            },
          ),
      )
      .expectInvalidTokenUseForbiddenBody(AuthenticationContextFixtures.invalidTokenUseForbiddenJson())
      .andReturn()
  }

  override fun assertUnauthorized() {
    mockMvc.getAuthMe().expectUnauthorized().andReturn()
  }

  override fun assertUnknownHumanClient() {
    mockMvc
      .perform(
        get("/api/v1/auth/me")
          .accept("application/json")
          .with(
            jwt().jwt { token ->
              val claims = AuthenticationContextFixtures.unknownHumanClientClaims()
              token
                .subject(claims.subject)
                .claim(CognitoJwtClaims.TOKEN_USE, "access")
                .claim(CognitoJwtClaims.PREFERRED_USERNAME, claims.preferredUsername!!)
                .claim(CognitoJwtClaims.CLIENT_ID, claims.clientId!!)
            },
          ),
      )
      .expectUnknownClientForbiddenBody(AuthenticationContextFixtures.unknownClientForbiddenJson())
      .andReturn()
  }

  private fun aliceAccessJwt() = accessJwt(AuthenticationContextFixtures.aliceAccessTokenClaims())

  private fun accessJwt(claims: UserTokenClaims) =
    jwt().jwt { token ->
      token
        .subject(claims.subject)
        .claim(CognitoJwtClaims.TOKEN_USE, claims.tokenUse)
        .claim(CognitoJwtClaims.CLIENT_ID, claims.clientId!!)
      claims.username?.let { token.claim(CognitoJwtClaims.USERNAME, it) }
      claims.preferredUsername?.let { token.claim(CognitoJwtClaims.PREFERRED_USERNAME, it) }
      claims.email?.let { token.claim(CognitoJwtClaims.EMAIL, it) }
    }
}