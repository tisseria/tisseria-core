package com.tisseria.iam.application.workflow

import com.tisseria.iam.domain.api.HumanPasswordLoginApi
import com.tisseria.iam.domain.exception.AuthenticationFailures
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.AuthenticationPolicy
import com.tisseria.iam.domain.model.AuthenticationStep
import com.tisseria.iam.domain.model.ChallengeParameters
import com.tisseria.iam.domain.model.ChallengePhase
import com.tisseria.iam.domain.model.ChallengeResponse
import com.tisseria.iam.domain.model.ChallengeSession
import com.tisseria.iam.domain.model.ChallengeType
import com.tisseria.iam.domain.model.HumanLoginClientConfig
import com.tisseria.iam.domain.model.HumanLoginOutcome
import com.tisseria.iam.domain.model.PublicChallenge
import com.tisseria.iam.domain.spi.ChallengeSessionPort
import com.tisseria.iam.domain.spi.HumanLoginClientRegistrySpi
import com.tisseria.iam.domain.spi.IdentityProviderPort
import com.tisseria.iam.domain.spi.model.ProviderOutcome
import com.tisseria.iam.domain.validator.AuthenticationRequestValidator
import java.time.Clock
import java.time.Duration
import org.slf4j.LoggerFactory

class AuthenticationOrchestrator(
  private val loginClientRegistry: HumanLoginClientRegistrySpi,
  private val identities: IdentityProviderPort,
  private val sessions: ChallengeSessionPort,
  private val interpreter: ProviderOutcomeInterpreter,
  private val evaluator: AuthenticationPolicyEvaluator,
  private val manager: AuthenticationChallengeManager,
  private val accessGuard: AccountAccessGuard,
  private val activation: MembershipActivationService,
  private val policy: AuthenticationPolicy,
  private val clock: Clock,
  private val sessionTtl: Duration,
) : HumanPasswordLoginApi {

  override fun login(username: String, password: String, productCode: String): HumanLoginOutcome {
    AuthenticationRequestValidator.requireCredentials(username, password)
    val normalizedUser = username.trim()
    val normalizedProduct = productCode.trim()
    val client = clientFor(normalizedProduct)
    val providerOutcome = identities.authenticate(client, normalizedUser, password)
    if (providerOutcome is ProviderOutcome.Challenge &&
      providerOutcome.type == ChallengeType.MFA_SETUP_REQUIRED &&
      providerOutcome.type !in policy.enabledChallenges
    ) {
      log.warn("auth.login.challenge_disabled product={} type={}", normalizedProduct, providerOutcome.type)
      throw AuthenticationFailures.exception(IamErrorCode.CHALLENGE_NOT_ENABLED)
    }
    val step =
      evaluator.evaluate(interpreter.interpret(providerOutcome, client, normalizedUser)).withProduct(normalizedProduct)
    return materialize(step)
  }

  override fun respondToChallenge(
    challengeId: String,
    productCode: String,
    response: ChallengeResponse,
  ): HumanLoginOutcome {
    val normalizedProduct = productCode.trim()
    val client = clientFor(normalizedProduct)
    return materialize(manager.respond(challengeId.trim(), normalizedProduct, response, client))
  }

  private fun materialize(step: AuthenticationStep): HumanLoginOutcome =
    when (step) {
      is AuthenticationStep.Failed -> {
        log.warn("auth.login.failed code={}", step.code)
        throw AuthenticationFailures.exception(step.code)
      }
      is AuthenticationStep.Authenticated -> materializeAuthenticated(step)
      is AuthenticationStep.Challenge -> materializeChallenge(step)
    }

  private fun materializeAuthenticated(step: AuthenticationStep.Authenticated): HumanLoginOutcome {
    val candidateKeys =
      buildSet {
        add(step.username)
        addAll(JwtPayloadIdentifiers.extract(step.tokens.accessToken))
      }
    val matchedKey =
      if (policy.forcePasswordChangeOnCompromise) {
        candidateKeys.firstOrNull { accessGuard.requiresPasswordChange(it) }
      } else {
        null
      }
    if (matchedKey != null) {
      accessGuard.linkCompromiseAlias(step.username, matchedKey)
      log.warn(
        "auth.login.password_change_forced product={} username={} matchedKey={} reason={}",
        step.productCode,
        step.username,
        matchedKey,
        SECURITY_COMPROMISE,
      )
      val client = clientFor(step.productCode)
      identities.revokeSessions(client.userPoolId, step.username)
      return materializeChallenge(
        AuthenticationStep.Challenge(
          type = ChallengeType.PASSWORD_CHANGE_REQUIRED,
          providerSession = "",
          providerChallengeName = "",
          phase = ChallengePhase.LOCAL_PASSWORD_CHANGE,
          username = step.username,
          productCode = step.productCode,
          reason = SECURITY_COMPROMISE,
        ),
      )
    }
    val emailChallenge = emailVerificationChallenge(step)
    if (emailChallenge != null) {
      return emailChallenge
    }
    JwtPayloadIdentifiers.subject(step.tokens.accessToken)?.let { activation.onAuthenticated(step.productCode, it) }
    log.info("auth.login.authenticated product={} username={}", step.productCode, step.username)
    return HumanLoginOutcome.Authenticated(step.tokens)
  }

  private fun emailVerificationChallenge(step: AuthenticationStep.Authenticated): HumanLoginOutcome? {
    if (ChallengeType.EMAIL_OTP_REQUIRED !in policy.enabledChallenges) {
      return null
    }
    val client = clientFor(step.productCode)
    val verified = identities.humanAuthAttributes(client, step.username)?.emailVerified ?: return null
    if (verified) {
      return null
    }
    identities.sendEmailAttributeCode(step.tokens.accessToken)
    log.info("auth.login.email_verification_required product={} username={}", step.productCode, step.username)
    return materializeChallenge(
      AuthenticationStep.Challenge(
        type = ChallengeType.EMAIL_OTP_REQUIRED,
        providerSession = "",
        providerChallengeName = "email",
        phase = ChallengePhase.LOCAL_EMAIL_VERIFICATION,
        username = step.username,
        productCode = step.productCode,
        pendingAccessToken = step.tokens.accessToken,
        pendingRefreshToken = step.tokens.refreshToken,
        pendingExpiresInSeconds = step.tokens.expiresInSeconds,
      ),
    )
  }

  private fun materializeChallenge(step: AuthenticationStep.Challenge): HumanLoginOutcome {
    if (step.type !in policy.enabledChallenges) {
      log.warn("auth.login.challenge_disabled product={} type={}", step.productCode, step.type)
      throw AuthenticationFailures.exception(IamErrorCode.CHALLENGE_NOT_ENABLED)
    }
    val now = clock.instant()
    val draft =
      ChallengeSession(
        id = "",
        type = step.type,
        providerSession = step.providerSession,
        providerChallengeName = step.providerChallengeName,
        productCode = step.productCode,
        username = step.username,
        binding = step.productCode,
        expiresAt = now.plus(sessionTtl),
        attempts = 0,
        phase = step.phase,
        reason = step.reason,
        parameters = step.parameters,
        pendingAccessToken = step.pendingAccessToken,
        pendingRefreshToken = step.pendingRefreshToken,
        pendingExpiresInSeconds = step.pendingExpiresInSeconds,
      )
    val stored =
      if (step.replacesId == null) {
        sessions.save(draft, now)
      } else {
        sessions.replace(step.replacesId, draft, now)
      }
    activation.onChallengeRequired(stored.productCode, stored.username)
    log.info(
      "auth.login.challenge_required product={} username={} type={} phase={} challengeId={} reason={}",
      stored.productCode,
      stored.username,
      stored.type,
      stored.phase,
      stored.id,
      stored.reason,
    )
    return HumanLoginOutcome.ChallengeRequired(
      PublicChallenge(
        id = stored.id,
        type = stored.type,
        reason = stored.reason,
        parameters = publicParameters(stored.parameters),
      ),
    )
  }

  private fun publicParameters(parameters: ChallengeParameters): ChallengeParameters =
    ChallengeParameters(
      destination = parameters.destination,
      secretCode = parameters.secretCode,
    )

  private fun clientFor(productCode: String): HumanLoginClientConfig =
    loginClientRegistry.loginClientForProduct(productCode)
      ?: throw IamException(IamErrorCode.UNKNOWN_PRODUCT, "Unknown or unconfigured product: $productCode")

  private fun AuthenticationStep.withProduct(productCode: String): AuthenticationStep =
    when (this) {
      is AuthenticationStep.Challenge -> copy(productCode = productCode)
      is AuthenticationStep.Authenticated -> copy(productCode = productCode)
      is AuthenticationStep.Failed -> this
    }

  companion object {
    const val SECURITY_COMPROMISE = "SECURITY_COMPROMISE"

    private val log = LoggerFactory.getLogger(AuthenticationOrchestrator::class.java)
  }
}
