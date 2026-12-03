package com.tisseria.iam.application.workflow

import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.model.AuthenticationStep
import com.tisseria.iam.domain.model.ChallengeParameters
import com.tisseria.iam.domain.model.ChallengePhase
import com.tisseria.iam.domain.model.ChallengeSession
import com.tisseria.iam.domain.model.ChallengeType
import com.tisseria.iam.domain.model.HumanLoginClientConfig
import com.tisseria.iam.domain.spi.IdentityProviderPort
import com.tisseria.iam.domain.spi.model.ProviderOutcome
import java.time.Instant
import org.slf4j.LoggerFactory

class ProviderOutcomeInterpreter(
  private val identities: IdentityProviderPort,
) {
  fun interpret(
    outcome: ProviderOutcome,
    client: HumanLoginClientConfig,
    username: String,
  ): AuthenticationStep =
    when (outcome) {
      is ProviderOutcome.Authenticated -> AuthenticationStep.Authenticated(outcome.tokens, username)
      is ProviderOutcome.Challenge -> interpretChallenge(outcome, client, username)
    }

  private fun interpretChallenge(
    outcome: ProviderOutcome.Challenge,
    client: HumanLoginClientConfig,
    username: String,
  ): AuthenticationStep {
    val type = outcome.type ?: run {
      log.warn("auth.provider.challenge_unsupported name={}", outcome.providerChallengeName)
      return AuthenticationStep.Failed(IamErrorCode.UNSUPPORTED_CHALLENGE)
    }
    if (outcome.providerSession.isBlank()) {
      log.error("auth.provider.session_missing type={}", type)
      return AuthenticationStep.Failed(IamErrorCode.IDENTITY_PROVIDER_ERROR)
    }
    if (type == ChallengeType.MFA_SETUP_REQUIRED) {
      val association =
        identities.associateSoftwareToken(
          client,
          draftSession(outcome, username),
        )
      if (association.providerSession.isBlank() || association.secretCode.isBlank()) {
        log.error("auth.mfa.setup.association_failed username={}", username)
        return AuthenticationStep.Failed(IamErrorCode.IDENTITY_PROVIDER_ERROR)
      }
      return AuthenticationStep.Challenge(
        type = ChallengeType.MFA_SETUP_REQUIRED,
        providerSession = association.providerSession,
        providerChallengeName = "MFA_SETUP",
        phase = ChallengePhase.MFA_SETUP_VERIFY,
        username = username,
        productCode = "",
        parameters = ChallengeParameters(secretCode = association.secretCode),
      )
    }
    return AuthenticationStep.Challenge(
      type = type,
      providerSession = outcome.providerSession,
      providerChallengeName = outcome.providerChallengeName,
      phase = ChallengePhase.PROVIDER,
      username = username,
      productCode = "",
      parameters = outcome.parameters,
    )
  }

  private fun draftSession(outcome: ProviderOutcome.Challenge, username: String): ChallengeSession =
    ChallengeSession(
      id = "",
      type = ChallengeType.MFA_SETUP_REQUIRED,
      providerSession = outcome.providerSession,
      providerChallengeName = outcome.providerChallengeName,
      productCode = "",
      username = username,
      binding = "",
      expiresAt = Instant.EPOCH,
      attempts = 0,
      phase = ChallengePhase.PROVIDER,
      reason = null,
      parameters = ChallengeParameters(),
    )

  companion object {
    private val log = LoggerFactory.getLogger(ProviderOutcomeInterpreter::class.java)
  }
}
