package com.tisseria.iam.domain.model

data class ChallengeParameters(
  val destination: String? = null,
  val secretCode: String? = null,
)

data class PublicChallenge(
  val id: String,
  val type: ChallengeType,
  val reason: String? = null,
  val parameters: ChallengeParameters = ChallengeParameters(),
)
