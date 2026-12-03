package com.tisseria.iam.domain.model

import com.tisseria.iam.domain.exception.IamErrorCode

sealed interface AuthenticationStep {
  data class Authenticated(
    val tokens: HumanLoginTokens,
    val username: String,
    val productCode: String = "",
  ) : AuthenticationStep

  data class Challenge(
    val type: ChallengeType,
    val providerSession: String,
    val providerChallengeName: String,
    val phase: ChallengePhase,
    val username: String,
    val productCode: String,
    val reason: String? = null,
    val parameters: ChallengeParameters = ChallengeParameters(),
    val replacesId: String? = null,
  ) : AuthenticationStep

  data class Failed(val code: IamErrorCode) : AuthenticationStep
}
