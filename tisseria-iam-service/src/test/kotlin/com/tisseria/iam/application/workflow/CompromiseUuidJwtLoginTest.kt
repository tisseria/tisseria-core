package com.tisseria.iam.application.workflow

import com.tisseria.iam.application.workflow.challenge.PasswordChangeHandler
import com.tisseria.iam.domain.model.AuthenticationPolicy
import com.tisseria.iam.domain.model.ChallengeResponse
import com.tisseria.iam.domain.model.ChallengeType
import com.tisseria.iam.domain.model.HumanLoginClientConfig
import com.tisseria.iam.domain.model.HumanLoginOutcome
import com.tisseria.iam.domain.model.HumanLoginTokens
import com.tisseria.iam.domain.spi.HumanLoginClientRegistrySpi
import com.tisseria.iam.domain.spi.IdentityProviderPort
import com.tisseria.iam.domain.spi.model.PasswordResetDispatch
import com.tisseria.iam.domain.spi.model.ProviderOutcome
import com.tisseria.iam.domain.spi.model.SoftwareTokenAssociation
import com.tisseria.iam.infra.secondary.inmemory.InMemoryMembershipStore
import com.tisseria.iam.infra.secondary.session.InMemoryAccountSecurityStateStore
import com.tisseria.iam.infra.secondary.session.InMemoryChallengeSessionStore
import com.tisseria.iam.testutil.MutableClock
import java.time.Duration
import java.time.Instant
import java.util.Base64
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Test

class CompromiseUuidJwtLoginTest {
  @Test
  fun `compromise stored under Cognito UUID forces password change on email login and allows same-second JWT after rotation`() {
    val uuid = "81c305c0-a0c1-70f1-abcd-1234567890ab"
    val email = "real.user@tisseria.example"
    val clock = MutableClock(Instant.parse("2026-06-01T12:00:00.450Z"))
    val securityState = InMemoryAccountSecurityStateStore()
    val accessGuard = AccountAccessGuard(securityState)
    val sessions = InMemoryChallengeSessionStore()
    val policy =
      AuthenticationPolicy(
        forcePasswordChangeOnCompromise = true,
        enabledChallenges = setOf(ChallengeType.PASSWORD_CHANGE_REQUIRED),
      )
    val jwtToken = fakeJwt("""{"sub":"$uuid","username":"$uuid","token_use":"access"}""")

    val fakeCognito =
      object : IdentityProviderPort {
        override fun authenticate(client: HumanLoginClientConfig, username: String, password: String): ProviderOutcome =
          ProviderOutcome.Authenticated(HumanLoginTokens(jwtToken, "Bearer", 3600, "refresh"))

        override fun respond(
          client: HumanLoginClientConfig,
          session: com.tisseria.iam.domain.model.ChallengeSession,
          response: ChallengeResponse,
        ): ProviderOutcome = error("unused")

        override fun associateSoftwareToken(
          client: HumanLoginClientConfig,
          session: com.tisseria.iam.domain.model.ChallengeSession,
        ): SoftwareTokenAssociation = error("unused")

        override fun verifySoftwareToken(
          client: HumanLoginClientConfig,
          session: com.tisseria.iam.domain.model.ChallengeSession,
          code: String,
        ): String = error("unused")

        override fun completeSoftwareTokenSetup(
          client: HumanLoginClientConfig,
          session: com.tisseria.iam.domain.model.ChallengeSession,
        ): ProviderOutcome = error("unused")

        override fun beginTotpEnrollment(accessToken: String): SoftwareTokenAssociation = error("unused")

        override fun confirmTotpEnrollment(accessToken: String, code: String) = Unit

        override fun requestPasswordReset(client: HumanLoginClientConfig, username: String): PasswordResetDispatch =
          PasswordResetDispatch.ACCEPTED

        override fun confirmPasswordReset(
          client: HumanLoginClientConfig,
          username: String,
          code: String,
          newPassword: String,
        ) = Unit

        override fun setPermanentPassword(client: HumanLoginClientConfig, username: String, password: String) = Unit

        override fun revokeSessions(userPoolId: String, username: String) = Unit

        override fun provisionPermanentUser(
          client: HumanLoginClientConfig,
          username: String,
          password: String,
          email: String,
        ) = Unit

        override fun provisionTemporaryUser(
          client: HumanLoginClientConfig,
          username: String,
          password: String,
          email: String,
        ) = Unit

        override fun openHumanIdentity(
          client: HumanLoginClientConfig,
          username: String,
          password: String,
          email: String,
        ): String = "sub-$username"

        override fun resolveHumanSubject(client: HumanLoginClientConfig, loginUsername: String): String? = null

        override fun refresh(
          client: HumanLoginClientConfig,
          username: String,
          refreshToken: String,
        ): HumanLoginTokens = HumanLoginTokens(refreshToken, "Bearer", 3600, null)
      }

    val registry =
      object : HumanLoginClientRegistrySpi {
        override fun loginClientForProduct(productCode: String): HumanLoginClientConfig =
          HumanLoginClientConfig("pool-1", "client-1", "secret-1")
      }

    val interpreter = ProviderOutcomeInterpreter(fakeCognito)
    val evaluator = AuthenticationPolicyEvaluator(policy)
    val manager =
      AuthenticationChallengeManager(
        sessions = sessions,
        registry = ChallengeHandlerRegistry(listOf(PasswordChangeHandler(fakeCognito, interpreter, accessGuard, clock))),
        evaluator = evaluator,
        policy = policy,
        clock = clock,
        maxAttempts = 5,
      )
    val orchestrator =
      AuthenticationOrchestrator(
        loginClientRegistry = registry,
        identities = fakeCognito,
        sessions = sessions,
        interpreter = interpreter,
        evaluator = evaluator,
        manager = manager,
        accessGuard = accessGuard,
        activation = MembershipActivationService(InMemoryMembershipStore(), fakeCognito, registry, clock),
        policy = policy,
        clock = clock,
        sessionTtl = Duration.ofMinutes(5),
      )
    val securityService = AccountSecurityService(securityState, fakeCognito, accessGuard, "pool-1", clock)

    // 1. Compromise recorded from a real Cognito Access Token: ONLY the UUID is present (no email claim).
    securityService.markCompromised(setOf(uuid))

    // 2. User logs in with their email; Cognito returns a JWT containing sub=uuid.
    val loginOutcome = orchestrator.login(email, "old-secret", "tisseria")
    val challenge = assertInstanceOf(HumanLoginOutcome.ChallengeRequired::class.java, loginOutcome)
    assertEquals(ChallengeType.PASSWORD_CHANGE_REQUIRED, challenge.challenge.type)
    assertEquals(AuthenticationOrchestrator.SECURITY_COMPROMISE, challenge.challenge.reason)

    // 3. User sets a new password 10 seconds later (at .450s).
    clock.advance(Duration.ofSeconds(10))
    val respondOutcome =
      orchestrator.respondToChallenge(
        challenge.challenge.id,
        "tisseria",
        ChallengeResponse.PasswordChange("NewStrongPass123!"),
      )
    assertInstanceOf(HumanLoginOutcome.Authenticated::class.java, respondOutcome)

    // 4. Cognito JWT issued in the same second has truncated iat (.000Z) — must be ALLOWED!
    accessGuard.assertTokenAllowed(uuid, uuid, Instant.parse("2026-06-01T12:00:10Z"))
  }

  private fun fakeJwt(payloadJson: String): String {
    val encoder = Base64.getUrlEncoder().withoutPadding()
    val header = encoder.encodeToString("""{"alg":"RS256","typ":"JWT"}""".toByteArray())
    val payload = encoder.encodeToString(payloadJson.toByteArray())
    return "$header.$payload.sig"
  }
}
