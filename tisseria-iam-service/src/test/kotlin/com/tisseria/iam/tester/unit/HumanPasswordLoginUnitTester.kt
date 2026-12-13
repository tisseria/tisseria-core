package com.tisseria.iam.tester.unit

import com.tisseria.iam.application.workflow.AccountAccessGuard
import com.tisseria.iam.application.workflow.AccountSecurityService
import com.tisseria.iam.application.workflow.AuthenticationChallengeManager
import com.tisseria.iam.application.workflow.AuthenticationOrchestrator
import com.tisseria.iam.application.workflow.MembershipActivationService
import com.tisseria.iam.application.workflow.AuthenticationPolicyEvaluator
import com.tisseria.iam.application.workflow.ChallengeHandlerRegistry
import com.tisseria.iam.application.workflow.MfaEnrollmentService
import com.tisseria.iam.application.workflow.PasswordRecoveryService
import com.tisseria.iam.application.workflow.ProviderOutcomeInterpreter
import com.tisseria.iam.application.workflow.UserProvisioningService
import com.tisseria.iam.application.workflow.challenge.MfaSelectionHandler
import com.tisseria.iam.application.workflow.challenge.MfaSetupHandler
import com.tisseria.iam.application.workflow.challenge.PasswordChangeHandler
import com.tisseria.iam.application.workflow.challenge.VerificationCodeHandler
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.AuthenticationPolicy
import com.tisseria.iam.domain.model.ChallengeParameters
import com.tisseria.iam.domain.model.ChallengePhase
import com.tisseria.iam.domain.model.ChallengeResponse
import com.tisseria.iam.domain.model.ChallengeSession
import com.tisseria.iam.domain.model.ChallengeType
import com.tisseria.iam.domain.model.HumanLoginClientConfig
import com.tisseria.iam.domain.spi.HumanLoginClientRegistrySpi
import com.tisseria.iam.infra.secondary.cognito.CognitoChallengeMapper
import com.tisseria.iam.infra.secondary.cognito.CognitoErrorMapper
import com.tisseria.iam.infra.secondary.cognito.CognitoOperation
import com.tisseria.iam.infra.secondary.inmemory.InMemoryMembershipStore
import com.tisseria.iam.infra.secondary.inmemory.ScriptedIdentityProvider
import com.tisseria.iam.infra.secondary.session.InMemoryAccountSecurityStateStore
import com.tisseria.iam.infra.secondary.session.InMemoryChallengeSessionStore
import com.tisseria.iam.tester.HumanPasswordLoginTester
import com.tisseria.iam.testutil.MutableClock
import com.tisseria.iam.testutil.fluent.HumanPasswordLoginTesterResult
import java.time.Duration
import java.time.Instant
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import software.amazon.awssdk.services.cognitoidentityprovider.model.NotAuthorizedException

class HumanPasswordLoginUnitTester : HumanPasswordLoginTester {
  private val clock = MutableClock(MutableClock.START)
  private val identities = ScriptedIdentityProvider()
  private val sessions = InMemoryChallengeSessionStore()
  private val securityState = InMemoryAccountSecurityStateStore()
  private val registry =
    object : HumanLoginClientRegistrySpi {
      override fun loginClientForProduct(productCode: String): HumanLoginClientConfig? =
        if (productCode == "tisseria") {
          HumanLoginClientConfig("ca-central-1_TestPool", "6e2bvc08qgssveafoh8mpgkaqa", "secret")
        } else {
          null
        }
    }
  private val policy =
    AuthenticationPolicy(
      forcePasswordChangeOnCreation = false,
      forcePasswordChangeOnCompromise = true,
      enabledChallenges =
        setOf(
          ChallengeType.PASSWORD_CHANGE_REQUIRED,
          ChallengeType.EMAIL_OTP_REQUIRED,
          ChallengeType.TOTP_MFA_REQUIRED,
          ChallengeType.MFA_SETUP_REQUIRED,
          ChallengeType.MFA_SELECTION_REQUIRED,
        ),
    )
  private val accessGuard = AccountAccessGuard(securityState)
  private val interpreter = ProviderOutcomeInterpreter(identities)
  private val evaluator = AuthenticationPolicyEvaluator(policy)
  private val memberships = InMemoryMembershipStore()
  private val activation = MembershipActivationService(memberships, identities, registry, clock)
  private val manager =
    AuthenticationChallengeManager(
      sessions = sessions,
      registry =
        ChallengeHandlerRegistry(
          listOf(
            PasswordChangeHandler(identities, interpreter, accessGuard, clock),
            VerificationCodeHandler(ChallengeType.SMS_OTP_REQUIRED, identities, interpreter),
            VerificationCodeHandler(ChallengeType.EMAIL_OTP_REQUIRED, identities, interpreter),
            VerificationCodeHandler(ChallengeType.SMS_MFA_REQUIRED, identities, interpreter),
            VerificationCodeHandler(ChallengeType.TOTP_MFA_REQUIRED, identities, interpreter),
            MfaSelectionHandler(identities, interpreter, policy),
            MfaSetupHandler(identities, interpreter),
          ),
        ),
      evaluator = evaluator,
      policy = policy,
      clock = clock,
      maxAttempts = 5,
    )
  private val login =
    AuthenticationOrchestrator(
      loginClientRegistry = registry,
      identities = identities,
      sessions = sessions,
      interpreter = interpreter,
      evaluator = evaluator,
      manager = manager,
      accessGuard = accessGuard,
      activation = activation,
      policy = policy,
      clock = clock,
      sessionTtl = Duration.ofMinutes(3),
    )
  private val recovery = PasswordRecoveryService(registry, identities, accessGuard, clock)
  private val enrollment = MfaEnrollmentService(identities)
  private val security = AccountSecurityService(securityState, identities, accessGuard, "ca-central-1_TestPool", clock)
  private val provisioning = UserProvisioningService(registry, identities, policy)

  override fun clear() {
    clock.reset()
    identities.reset()
    sessions.clear()
    securityState.clear()
  }

  override fun login(username: String, password: String, productCode: String) =
    HumanPasswordLoginTesterResult(login.login(username, password, productCode))

  override fun respond(challengeId: String, productCode: String, response: ChallengeResponse) =
    HumanPasswordLoginTesterResult(login.respondToChallenge(challengeId, productCode, response))

  override fun assertUnknownProduct(productCode: String) {
    expect(IamErrorCode.UNKNOWN_PRODUCT) { login.login("user@example.com", "pw", productCode) }
  }

  override fun assertLoginRejected(username: String, password: String, productCode: String, code: IamErrorCode) {
    expect(code) { login.login(username, password, productCode) }
  }

  override fun assertRespondRejected(
    challengeId: String,
    productCode: String,
    response: ChallengeResponse,
    code: IamErrorCode,
  ) {
    expect(code) { login.respondToChallenge(challengeId, productCode, response) }
  }

  override fun provision(username: String, password: String, productCode: String, email: String) {
    provisioning.provision(username, password, productCode, email)
  }

  override fun assertProvisioningRollsBack() {
    identities.failNextPasswordSet = true
    expect(IamErrorCode.IDENTITY_PROVIDER_ERROR) {
      provisioning.provision("partial@tisseria.example", "secret", "tisseria", "partial@tisseria.example")
    }
    assertLoginRejected("partial@tisseria.example", "secret", "tisseria", IamErrorCode.INVALID_CREDENTIALS)
  }

  override fun requestReset(username: String, productCode: String) {
    recovery.requestReset(username, productCode)
  }

  override fun confirmReset(username: String, productCode: String, code: String, newPassword: String) {
    recovery.confirmReset(username, productCode, code, newPassword)
  }

  override fun assertConfirmRejected(
    username: String,
    productCode: String,
    code: String,
    newPassword: String,
    codeExpected: IamErrorCode,
  ) {
    expect(codeExpected) { recovery.confirmReset(username, productCode, code, newPassword) }
  }

  override fun beginTotp(accessToken: String): String = enrollment.beginTotp(accessToken).secretCode

  override fun confirmTotp(accessToken: String, code: String) {
    enrollment.confirmTotp(accessToken, code)
  }

  override fun markCompromised(username: String) {
    security.markCompromised(setOf(username))
  }

  override fun markCompromisedLinkedSubject(subject: String, loginEmail: String) {
    val at = clock.instant()
    securityState.markCompromised(subject, at)
    securityState.linkCompromiseLoginEmail(loginEmail, at)
  }

  override fun assertAccessRevoked(username: String, subject: String, issuedAt: Instant) {
    expect(IamErrorCode.ACCESS_REVOKED) { security.assertTokenAllowed(username, subject, issuedAt) }
  }

  override fun assertAccessAllowed(username: String, subject: String, issuedAt: Instant) {
    security.assertTokenAllowed(username, subject, issuedAt)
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
    val challengeError =
      CognitoErrorMapper.toIamException(
        NotAuthorizedException.builder().message("session=provider-secret").build(),
        CognitoOperation.CHALLENGE,
      )
    assertEquals(IamErrorCode.CHALLENGE_INVALID_OR_EXPIRED, challengeError.code)
    assertFalse(challengeError.message.contains("provider-secret"))
    assertEquals(ChallengeType.TOTP_MFA_REQUIRED, CognitoChallengeMapper.toType("SOFTWARE_TOKEN_MFA"))
    assertNull(CognitoChallengeMapper.toType("CUSTOM_CHALLENGE"))
    com.tisseria.iam.testutil.UnexpectedErrorContract.assertDoesNotLeak()
  }

  override fun failNextLogin(code: IamErrorCode) {
    identities.nextFailure = code
  }

  private fun expect(code: IamErrorCode, block: () -> Unit) {
    try {
      block()
      error("Expected $code")
    } catch (ex: IamException) {
      assertEquals(code, ex.code)
    }
  }
}
