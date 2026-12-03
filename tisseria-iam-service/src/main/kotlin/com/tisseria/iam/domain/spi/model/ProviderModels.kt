package com.tisseria.iam.domain.spi.model

import com.tisseria.iam.domain.model.ChallengeParameters
import com.tisseria.iam.domain.model.ChallengeType
import com.tisseria.iam.domain.model.HumanLoginTokens

sealed interface ProviderOutcome {
  data class Authenticated(val tokens: HumanLoginTokens) : ProviderOutcome

  data class Challenge(
    val type: ChallengeType?,
    val providerChallengeName: String,
    val providerSession: String,
    val parameters: ChallengeParameters = ChallengeParameters(),
  ) : ProviderOutcome
}

data class SoftwareTokenAssociation(
  val secretCode: String,
  val providerSession: String,
)

enum class PasswordResetDispatch {
  ACCEPTED,
  UNKNOWN_ACCOUNT,
}
