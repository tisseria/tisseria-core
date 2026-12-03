package com.tisseria.iam.application.workflow

import com.tisseria.iam.domain.model.AuthenticationStep
import com.tisseria.iam.domain.model.ChallengeResponse
import com.tisseria.iam.domain.model.ChallengeSession
import com.tisseria.iam.domain.model.ChallengeType
import com.tisseria.iam.domain.model.HumanLoginClientConfig

interface ChallengeHandler {
  val type: ChallengeType

  fun handle(
    session: ChallengeSession,
    response: ChallengeResponse,
    client: HumanLoginClientConfig,
  ): AuthenticationStep
}
