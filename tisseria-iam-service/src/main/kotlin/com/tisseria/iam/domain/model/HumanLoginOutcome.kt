package com.tisseria.iam.domain.model

sealed interface HumanLoginOutcome {
  data class Authenticated(val tokens: HumanLoginTokens) : HumanLoginOutcome

  data class ChallengeRequired(val challenge: PublicChallenge) : HumanLoginOutcome
}
