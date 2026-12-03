package com.tisseria.iam.domain.api

import com.tisseria.iam.domain.model.AuthenticatedMachine
import com.tisseria.iam.domain.model.UserTokenClaims

interface MachineAuthenticationContextApi {
  fun resolveFromTokenClaims(claims: UserTokenClaims): AuthenticatedMachine
}