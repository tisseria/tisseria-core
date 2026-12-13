package com.tisseria.iam.tester.integration

import com.tisseria.iam.domain.api.UserProvisioningApi
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.model.ChallengeParameters
import com.tisseria.iam.domain.model.ChallengePhase
import com.tisseria.iam.domain.model.ChallengeResponse
import com.tisseria.iam.domain.model.ChallengeSession
import com.tisseria.iam.domain.model.ChallengeType
import com.tisseria.iam.domain.model.HumanLoginOutcome
import com.tisseria.iam.generated.model.HumanLoginResponse
import com.tisseria.iam.generated.model.PasswordResetAcceptedResponse
import com.tisseria.iam.generated.model.TotpEnrollmentResponse
import com.tisseria.iam.infra.secondary.cognito.CognitoChallengeMapper
import com.tisseria.iam.infra.secondary.cognito.CognitoErrorMapper
import com.tisseria.iam.infra.secondary.cognito.CognitoOperation
import com.tisseria.iam.infra.secondary.inmemory.ScriptedIdentityProvider
import com.tisseria.iam.infra.secondary.session.InMemoryAccountSecurityStateStore
import com.tisseria.iam.infra.secondary.session.InMemoryChallengeSessionStore
import com.tisseria.iam.infra.security.CognitoJwtClaims
import com.tisseria.iam.tester.HumanPasswordLoginTester
import com.tisseria.iam.testutil.MutableClock
import com.tisseria.iam.testutil.fixture.AuthenticationContextFixtures
import com.tisseria.iam.testutil.fluent.HumanPasswordLoginTesterResult
import java.time.Duration
import java.time.Instant
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.springframework.http.MediaType
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt
import org.springframework.stereotype.Component
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import software.amazon.awssdk.services.cognitoidentityprovider.model.NotAuthorizedException
import tools.jackson.databind.ObjectMapper

@Component
class HumanPasswordLoginIntegrationTester(
  private val mockMvc: MockMvc,
  private val objectMapper: ObjectMapper,
  private val identities: ScriptedIdentityProvider,
  private val sessions: InMemoryChallengeSessionStore,
  private val securityState: InMemoryAccountSecurityStateStore,
  private val clock: MutableClock,
  private val provisioning: UserProvisioningApi,
) : HumanPasswordLoginTester {

  override fun clear() {
    clock.reset()
    identities.reset()
    sessions.clear()
    securityState.clear()
  }

  override fun login(username: String, password: String, productCode: String): HumanPasswordLoginTesterResult {
    val body =
      mockMvc.perform(
        post("/api/v1/auth/login")
          .contentType(MediaType.APPLICATION_JSON)
          .content("""{"username":"$username","password":"$password","productCode":"$productCode"}"""),
      ).andExpect(status().isOk)
        .andReturn()
        .response
        .contentAsString
    return result(body)
  }

  override fun respond(
    challengeId: String,
    productCode: String,
    response: ChallengeResponse,
  ): HumanPasswordLoginTesterResult {
    val payload =
      when (response) {
        is ChallengeResponse.PasswordChange -> """{"productCode":"$productCode","newPassword":"${response.newPassword}"}"""
        is ChallengeResponse.VerificationCode -> """{"productCode":"$productCode","code":"${response.code}"}"""
        is ChallengeResponse.MfaSelection -> """{"productCode":"$productCode","method":"${response.method}"}"""
      }
    val body =
      mockMvc.perform(
        post("/api/v1/auth/login/challenges/$challengeId/respond")
          .contentType(MediaType.APPLICATION_JSON)
          .content(payload),
      ).andExpect(status().isOk)
        .andReturn()
        .response
        .contentAsString
    return result(body)
  }

  override fun assertUnknownProduct(productCode: String) {
    expectLogin("user@example.com", "pw", productCode, IamErrorCode.UNKNOWN_PRODUCT)
  }

  override fun assertLoginRejected(username: String, password: String, productCode: String, code: IamErrorCode) {
    expectLogin(username, password, productCode, code)
  }

  override fun assertRespondRejected(
    challengeId: String,
    productCode: String,
    response: ChallengeResponse,
    code: IamErrorCode,
  ) {
    val payload =
      when (response) {
        is ChallengeResponse.PasswordChange -> """{"productCode":"$productCode","newPassword":"${response.newPassword}"}"""
        is ChallengeResponse.VerificationCode -> """{"productCode":"$productCode","code":"${response.code}"}"""
        is ChallengeResponse.MfaSelection -> """{"productCode":"$productCode","method":"${response.method}"}"""
      }
    expect(
      mockMvc.perform(
        post("/api/v1/auth/login/challenges/$challengeId/respond")
          .contentType(MediaType.APPLICATION_JSON)
          .content(payload),
      ),
      code,
    )
  }

  override fun provision(username: String, password: String, productCode: String, email: String) {
    provisioning.provision(username, password, productCode, email)
  }

  override fun assertProvisioningRollsBack() {
    identities.failNextPasswordSet = true
    try {
      provisioning.provision("partial@tisseria.example", "secret", "tisseria", "partial@tisseria.example")
      error("Expected IDENTITY_PROVIDER_ERROR")
    } catch (ex: com.tisseria.iam.domain.exception.IamException) {
      assertEquals(IamErrorCode.IDENTITY_PROVIDER_ERROR, ex.code)
    }
    assertLoginRejected("partial@tisseria.example", "secret", "tisseria", IamErrorCode.INVALID_CREDENTIALS)
  }

  override fun requestReset(username: String, productCode: String) {
    val body =
      mockMvc.perform(
        post("/api/v1/auth/password/forgot")
          .contentType(MediaType.APPLICATION_JSON)
          .content("""{"username":"$username","productCode":"$productCode"}"""),
      ).andExpect(status().isOk)
        .andReturn()
        .response
        .contentAsString
    val accepted = objectMapper.readValue(body, PasswordResetAcceptedResponse::class.java)
    assertEquals(PasswordResetAcceptedResponse.Status.ACCEPTED, accepted.status)
  }

  override fun confirmReset(username: String, productCode: String, code: String, newPassword: String) {
    mockMvc.perform(
      post("/api/v1/auth/password/confirm")
        .contentType(MediaType.APPLICATION_JSON)
        .content("""{"username":"$username","productCode":"$productCode","code":"$code","newPassword":"$newPassword"}"""),
    ).andExpect(status().isOk)
  }

  override fun assertConfirmRejected(
    username: String,
    productCode: String,
    code: String,
    newPassword: String,
    codeExpected: IamErrorCode,
  ) {
    expect(
      mockMvc.perform(
        post("/api/v1/auth/password/confirm")
          .contentType(MediaType.APPLICATION_JSON)
          .content("""{"username":"$username","productCode":"$productCode","code":"$code","newPassword":"$newPassword"}"""),
      ),
      codeExpected,
    )
  }

  override fun beginTotp(accessToken: String): String {
    val body =
      mockMvc.perform(
        post("/api/v1/auth/mfa/totp/enroll")
          .with(accessJwt(accessToken, accessToken.removePrefix("access:"))),
      ).andExpect(status().isOk)
        .andReturn()
        .response
        .contentAsString
    return objectMapper.readValue(body, TotpEnrollmentResponse::class.java).secretCode
  }

  override fun confirmTotp(accessToken: String, code: String) {
    mockMvc.perform(
      post("/api/v1/auth/mfa/totp/verify")
        .contentType(MediaType.APPLICATION_JSON)
        .content("""{"code":"$code"}""")
        .with(accessJwt(accessToken, accessToken.removePrefix("access:"))),
    ).andExpect(status().isNoContent)
  }

  override fun markCompromised(username: String) {
    mockMvc.perform(
      post("/api/v1/auth/security/compromise").with(accessJwt("token", username)),
    ).andExpect(status().isNoContent)
  }

  override fun markCompromisedLinkedSubject(subject: String, loginEmail: String) {
    val at = clock.instant()
    securityState.markCompromised(subject, at)
    securityState.linkCompromiseLoginEmail(loginEmail, at)
  }

  override fun assertAccessRevoked(username: String, subject: String, issuedAt: Instant) {
    mockMvc.perform(get("/api/v1/auth/me").with(accessJwt("token", username, subject, issuedAt)))
      .andExpect(status().isUnauthorized)
  }

  override fun assertAccessAllowed(username: String, subject: String, issuedAt: Instant) {
    mockMvc.perform(get("/api/v1/auth/me").with(accessJwt("token", username, subject, issuedAt)))
      .andExpect(status().isOk)
  }

  override fun advance(duration: Duration) {
    clock.advance(duration)
  }

  override fun assertConcurrentClaimAndReplay() {
    val now = clock.instant()
    val saved =
      sessions.save(
        ChallengeSession(
          id = "",
          type = ChallengeType.TOTP_MFA_REQUIRED,
          providerSession = "ps-hidden",
          providerChallengeName = "SOFTWARE_TOKEN_MFA",
          productCode = "tisseria",
          username = "alice@tisseria.example",
          binding = "tisseria",
          expiresAt = now.plusSeconds(60),
          attempts = 0,
          phase = ChallengePhase.PROVIDER,
          reason = null,
          parameters = ChallengeParameters(),
        ),
        now,
      )
    val start = CountDownLatch(1)
    val done = CountDownLatch(2)
    val winners = AtomicInteger()
    repeat(2) {
      Thread {
        start.await()
        if (sessions.claim(saved.id, "tisseria", now) != null) {
          winners.incrementAndGet()
        }
        done.countDown()
      }.start()
    }
    start.countDown()
    done.await()
    assertEquals(1, winners.get())
    sessions.complete(saved.id)
    assertNull(sessions.claim(saved.id, "tisseria", now))
  }

  override fun assertProviderErrorsDoNotLeak() {
    val loginError =
      CognitoErrorMapper.toIamException(
        NotAuthorizedException.builder().message("password=super-secret").build(),
        CognitoOperation.LOGIN,
      )
    assertEquals(IamErrorCode.INVALID_CREDENTIALS, loginError.code)
    assertFalse(loginError.message.contains("secret"))
    assertNull(CognitoChallengeMapper.toType("CUSTOM_CHALLENGE"))
    com.tisseria.iam.testutil.UnexpectedErrorContract.assertDoesNotLeak()
    identities.crashNextLogin = true
    mockMvc
      .perform(
        post("/api/v1/auth/login")
          .contentType(MediaType.APPLICATION_JSON)
          .content("""{"username":"alice@tisseria.example","password":"secret","productCode":"tisseria"}"""),
      )
      .andExpect(status().isInternalServerError)
      .andExpect(jsonPath("$.code").value(IamErrorCode.UNEXPECTED_ERROR.name))
      .andExpect(jsonPath("$.errorRef").value("ERR-001"))
      .andExpect(jsonPath("$.message").value("An unexpected error occurred"))
      .andExpect(jsonPath("$.timestamp").doesNotExist())
      .andExpect(jsonPath("$.path").doesNotExist())
      .andExpect(jsonPath("$.error").doesNotExist())
      .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("super-secret"))))
  }

  override fun failNextLogin(code: IamErrorCode) {
    identities.nextFailure = code
  }

  private fun result(body: String): HumanPasswordLoginTesterResult {
    val response = objectMapper.readValue(body, HumanLoginResponse::class.java)
    val outcome =
      when (response.status) {
        HumanLoginResponse.Status.AUTHENTICATED ->
          HumanLoginOutcome.Authenticated(
            com.tisseria.iam.domain.model.HumanLoginTokens(
              accessToken = response.accessToken ?: error("missing access token"),
              tokenType = response.tokenType ?: "Bearer",
              expiresInSeconds = response.expiresIn ?: 0,
              refreshToken = response.refreshToken,
            ),
          )
        HumanLoginResponse.Status.CHALLENGE_REQUIRED ->
          HumanLoginOutcome.ChallengeRequired(
            com.tisseria.iam.domain.model.PublicChallenge(
              id = response.challenge?.id ?: error("missing challenge"),
              type = ChallengeType.valueOf(response.challenge?.type ?: error("missing challenge type")),
              reason = response.challenge?.reason,
              parameters =
                ChallengeParameters(
                  destination = response.challenge?.parameters?.destination,
                  secretCode = response.challenge?.parameters?.secretCode,
                ),
            ),
          )
        null -> error("missing status")
      }
    return HumanPasswordLoginTesterResult(outcome, body)
  }

  private fun expectLogin(username: String, password: String, productCode: String, code: IamErrorCode) {
    expect(
      mockMvc.perform(
        post("/api/v1/auth/login")
          .contentType(MediaType.APPLICATION_JSON)
          .content("""{"username":"$username","password":"$password","productCode":"$productCode"}"""),
      ),
      code,
    )
  }

  private fun expect(result: ResultActions, code: IamErrorCode) {
    result.andExpect(status().`is`(statusOf(code)))
    if (code == IamErrorCode.UNKNOWN_PRODUCT) {
      result.andExpect(jsonPath("$.code").value(code.name))
    } else {
      result.andExpect(jsonPath("$.status").value("AUTHENTICATION_FAILED"))
      result.andExpect(jsonPath("$.error.code").value(code.name))
    }
  }

  private fun statusOf(code: IamErrorCode): Int =
    when (code) {
      IamErrorCode.INVALID_CREDENTIALS, IamErrorCode.ACCESS_REVOKED -> 401
      IamErrorCode.INVALID_CODE, IamErrorCode.INVALID_CHALLENGE_RESPONSE -> 400
      IamErrorCode.CHALLENGE_INVALID_OR_EXPIRED -> 410
      IamErrorCode.TOO_MANY_REQUESTS -> 429
      IamErrorCode.IDENTITY_PROVIDER_ERROR -> 502
      else -> 403
    }

  private fun accessJwt(
    tokenValue: String,
    username: String,
    subject: String = "integration-user",
    issuedAt: Instant? = null,
  ) = jwt().jwt { token ->
    token
      .tokenValue(tokenValue)
      .subject(subject)
      .claim(CognitoJwtClaims.TOKEN_USE, "access")
      .claim(CognitoJwtClaims.USERNAME, username)
      .claim(CognitoJwtClaims.CLIENT_ID, AuthenticationContextFixtures.TISSERIA_HUMAN_CLIENT_ID)
    if (issuedAt != null) {
      token.issuedAt(issuedAt)
    }
  }
}
