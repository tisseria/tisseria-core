package com.tisseria.iam.domain.api

import com.tisseria.iam.domain.model.HumanLoginTokens
import com.tisseria.iam.domain.model.UserTokenClaims

interface SessionLifecycleApi {
  fun refresh(productCode: String, username: String, refreshToken: String): HumanLoginTokens

  fun logout(caller: UserTokenClaims)
}
