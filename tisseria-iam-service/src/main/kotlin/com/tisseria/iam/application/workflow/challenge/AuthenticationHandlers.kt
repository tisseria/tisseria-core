package com.tisseria.iam.application.workflow.challenge

import com.tisseria.iam.application.workflow.AccountAccessGuard
import com.tisseria.iam.application.workflow.ChallengeHandler
import com.tisseria.iam.application.workflow.ProviderOutcomeInterpreter
import com.tisseria.iam.domain.exception.AuthenticationFailures
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.model.AuthenticationPolicy
import com.tisseria.iam.domain.model.AuthenticationStep
import com.tisseria.iam.domain.model.ChallengePhase
import com.tisseria.iam.domain.model.ChallengeResponse
import com.tisseria.iam.domain.model.ChallengeSession
import com.tisseria.iam.domain.model.ChallengeType
import com.tisseria.iam.domain.model.HumanLoginClientConfig
import com.tisseria.iam.domain.model.HumanLoginTokens
import com.tisseria.iam.domain.spi.IdentityProviderPort
import com.tisseria.iam.domain.validator.AuthenticationRequestValidator
import java.time.Clock
import org.slf4j.LoggerFactory

class PasswordChangeHandler(
  private val identities: IdentityProviderPort,
  private val interpreter: ProviderOutcomeInterpreter,
  private val accessGuard: AccountAccessGuard,
  private val clock: Clock,
) : ChallengeHandler {
  override val type = ChallengeType.PASSWORD_CHANGE_REQUIRED

  override fun handle(
    session: ChallengeSession,
    response: ChallengeResponse,
    client: HumanLoginClientConfig,
  ): AuthenticationStep {
    if (response !is ChallengeResponse.PasswordChange) {
      return AuthenticationStep.Failed(IamErrorCode.INVALID_CHALLENGE_RESPONSE)
    }
    AuthenticationRequestValidator.requireNewPassword(response.newPassword)
    if (session.phase == ChallengePhase.LOCAL_PASSWORD_CHANGE) {
      identities.setPermanentPassword(client, session.username, response.newPassword)
      val rotatedAt = clock.instant()
      accessGuard.markPasswordChanged(session.username, rotatedAt)
      val nextStep =
        withUsername(
          interpreter.interpret(
            identities.authenticate(client, session.username, response.newPassword),
            client,
            session.username,
          ),
          session,
        )
      if (nextStep is AuthenticationStep.Authenticated) {
        com.tisseria.iam.application.workflow.JwtPayloadIdentifiers.extract(nextStep.tokens.accessToken).forEach { key ->
          accessGuard.markPasswordChanged(key, rotatedAt)
        }
      }
      return nextStep
    }
    return withUsername(interpreter.interpret(identities.respond(client, session, response), client, session.username), session)
  }
}

class VerificationCodeHandler(
  override val type: ChallengeType,
  private val identities: IdentityProviderPort,
  private val interpreter: ProviderOutcomeInterpreter,
) : ChallengeHandler {
  init {
    require(
      type in setOf(
        ChallengeType.SMS_OTP_REQUIRED,
        ChallengeType.EMAIL_OTP_REQUIRED,
        ChallengeType.SMS_MFA_REQUIRED,
        ChallengeType.TOTP_MFA_REQUIRED,
      ),
    )
  }

  override fun handle(
    session: ChallengeSession,
    response: ChallengeResponse,
    client: HumanLoginClientConfig,
  ): AuthenticationStep {
    if (response !is ChallengeResponse.VerificationCode) {
      return AuthenticationStep.Failed(IamErrorCode.INVALID_CHALLENGE_RESPONSE)
    }
    AuthenticationRequestValidator.requireVerificationCode(response.code)
    if (session.phase == ChallengePhase.LOCAL_EMAIL_VERIFICATION) {
      val accessToken = session.pendingAccessToken?.trim().orEmpty()
      if (accessToken.isEmpty()) {
        return AuthenticationStep.Failed(IamErrorCode.CHALLENGE_INVALID_OR_EXPIRED)
      }
      identities.confirmEmailAttribute(accessToken, response.code)
      return AuthenticationStep.Authenticated(
        tokens =
          HumanLoginTokens(
            accessToken = accessToken,
            tokenType = "Bearer",
            expiresInSeconds = session.pendingExpiresInSeconds ?: 0,
            refreshToken = session.pendingRefreshToken,
          ),
        username = session.username,
        productCode = session.productCode,
      )
    }
    return withUsername(interpreter.interpret(identities.respond(client, session, response), client, session.username), session)
  }
}

class MfaSelectionHandler(
  private val identities: IdentityProviderPort,
  private val interpreter: ProviderOutcomeInterpreter,
  private val policy: AuthenticationPolicy,
) : ChallengeHandler {
  override val type = ChallengeType.MFA_SELECTION_REQUIRED

  override fun handle(
    session: ChallengeSession,
    response: ChallengeResponse,
    client: HumanLoginClientConfig,
  ): AuthenticationStep {
    if (response !is ChallengeResponse.MfaSelection) {
      return AuthenticationStep.Failed(IamErrorCode.INVALID_CHALLENGE_RESPONSE)
    }
    val selected = canonicalMethod(response.method) ?: return AuthenticationStep.Failed(IamErrorCode.INVALID_CHALLENGE_RESPONSE)
    val selectedType =
      if (selected == "SMS_MFA") ChallengeType.SMS_MFA_REQUIRED else ChallengeType.TOTP_MFA_REQUIRED
    if (selectedType !in policy.enabledChallenges) {
      log.warn("auth.mfa.selection_disabled method={}", selected)
      return AuthenticationStep.Failed(IamErrorCode.CHALLENGE_NOT_ENABLED)
    }
    return withUsername(
      interpreter.interpret(
        identities.respond(client, session, ChallengeResponse.MfaSelection(selected)),
        client,
        session.username,
      ),
      session,
    )
  }

  private fun canonicalMethod(method: String): String? =
    when (method.trim().uppercase()) {
      "TOTP", "SOFTWARE_TOKEN_MFA", "TOTP_MFA_REQUIRED" -> "SOFTWARE_TOKEN_MFA"
      "SMS", "SMS_MFA", "SMS_MFA_REQUIRED" -> "SMS_MFA"
      else -> null
    }

  companion object {
    private val log = LoggerFactory.getLogger(MfaSelectionHandler::class.java)
  }
}

class MfaSetupHandler(
  private val identities: IdentityProviderPort,
  private val interpreter: ProviderOutcomeInterpreter,
) : ChallengeHandler {
  override val type = ChallengeType.MFA_SETUP_REQUIRED

  override fun handle(
    session: ChallengeSession,
    response: ChallengeResponse,
    client: HumanLoginClientConfig,
  ): AuthenticationStep {
    if (session.phase != ChallengePhase.MFA_SETUP_VERIFY || response !is ChallengeResponse.VerificationCode) {
      return AuthenticationStep.Failed(IamErrorCode.INVALID_CHALLENGE_RESPONSE)
    }
    AuthenticationRequestValidator.requireVerificationCode(response.code)
    val verifiedSession = identities.verifySoftwareToken(client, session, response.code)
    if (verifiedSession.isBlank()) {
      log.error("auth.mfa.setup.verify_failed challengeId={} username={}", session.id, session.username)
      throw AuthenticationFailures.exception(IamErrorCode.IDENTITY_PROVIDER_ERROR)
    }
    val continued = session.copy(providerSession = verifiedSession, providerChallengeName = "MFA_SETUP")
    return withUsername(
      interpreter.interpret(identities.completeSoftwareTokenSetup(client, continued), client, session.username),
      session,
    )
  }

  companion object {
    private val log = LoggerFactory.getLogger(MfaSetupHandler::class.java)
  }
}

private fun withUsername(step: AuthenticationStep, session: ChallengeSession): AuthenticationStep =
  when (step) {
    is AuthenticationStep.Authenticated ->
      step.copy(username = session.username, productCode = session.productCode.ifBlank { step.productCode })
    is AuthenticationStep.Challenge ->
      step.copy(username = session.username, productCode = session.productCode.ifBlank { step.productCode })
    is AuthenticationStep.Failed -> step
  }
