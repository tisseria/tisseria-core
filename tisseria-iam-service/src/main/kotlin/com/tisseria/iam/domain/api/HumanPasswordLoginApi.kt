package com.tisseria.iam.domain.api

import com.tisseria.iam.domain.model.ChallengeResponse
import com.tisseria.iam.domain.model.HumanLoginOutcome

interface HumanPasswordLoginApi {
  fun login(username: String, password: String, productCode: String): HumanLoginOutcome

  fun respondToChallenge(
    challengeId: String,
    productCode: String,
    response: ChallengeResponse,
  ): HumanLoginOutcome
}
