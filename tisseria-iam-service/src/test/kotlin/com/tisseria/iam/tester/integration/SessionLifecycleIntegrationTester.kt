package com.tisseria.iam.tester.integration

import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.model.HumanLoginTokens
import com.tisseria.iam.generated.model.RefreshTokenResponse
import com.tisseria.iam.infra.secondary.inmemory.ScriptedIdentityProvider
import com.tisseria.iam.infra.security.CognitoJwtClaims
import com.tisseria.iam.tester.SessionLifecycleTester
import com.tisseria.iam.testutil.fluent.RefreshTesterResult
import org.springframework.http.MediaType
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt
import org.springframework.stereotype.Component
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import tools.jackson.databind.ObjectMapper

@Component
class SessionLifecycleIntegrationTester(
  private val mockMvc: MockMvc,
  private val objectMapper: ObjectMapper,
  private val identities: ScriptedIdentityProvider,
) : SessionLifecycleTester {

  override fun clear() {
    identities.reset()
  }

  override fun refresh(productCode: String, username: String, refreshToken: String): RefreshTesterResult {
    val body =
      mockMvc.perform(
        post("/api/v1/auth/refresh")
          .contentType(MediaType.APPLICATION_JSON)
          .content(payload(productCode, username, refreshToken)),
      ).andExpect(status().isOk)
        .andReturn()
        .response
        .contentAsString
    val dto = objectMapper.readValue(body, RefreshTokenResponse::class.java)
    return RefreshTesterResult(
      HumanLoginTokens(
        accessToken = dto.accessToken,
        tokenType = dto.tokenType,
        expiresInSeconds = dto.expiresIn,
        refreshToken = dto.refreshToken,
      ),
    )
  }

  override fun logout(clientId: String, username: String) {
    mockMvc.perform(post("/api/v1/auth/logout").with(token(clientId, username)))
      .andExpect(status().isNoContent)
  }

  override fun assertRefreshFails(
    productCode: String,
    username: String,
    refreshToken: String,
    expected: IamErrorCode,
  ) {
    mockMvc.perform(
      post("/api/v1/auth/refresh")
        .contentType(MediaType.APPLICATION_JSON)
        .content(payload(productCode, username, refreshToken)),
    ).andExpect(status().isUnauthorized)
      .andExpect(jsonPath("$.error.code").value(expected.name))
  }

  override fun assertLogoutFails(clientId: String, username: String, expected: IamErrorCode) {
    mockMvc.perform(post("/api/v1/auth/logout").with(token(clientId, username)))
      .andExpect(status().isForbidden)
      .andExpect(jsonPath("$.code").value(expected.name))
  }

  private fun payload(productCode: String, username: String, refreshToken: String) =
    """{"username":"$username","refreshToken":"$refreshToken","productCode":"$productCode"}"""

  private fun token(clientId: String, username: String) =
    jwt().jwt { builder ->
      builder.subject("sub-$username")
        .claim(CognitoJwtClaims.TOKEN_USE, "access")
        .claim(CognitoJwtClaims.CLIENT_ID, clientId)
        .claim(CognitoJwtClaims.USERNAME, username)
    }
}
