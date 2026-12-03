package com.tisseria.iam.domain.model

data class AuthenticationPolicy(
  val forcePasswordChangeOnCreation: Boolean = false,
  val forcePasswordChangeOnCompromise: Boolean = true,
  val enabledChallenges: Set<ChallengeType>,
)
