package com.tisseria.iam.domain.api

import com.tisseria.iam.domain.model.AccessContext
import com.tisseria.iam.domain.model.UserTokenClaims

interface ResolveEffectiveAccessApi {
  fun resolveForHuman(callerClaims: UserTokenClaims, tenantId: String): AccessContext

  fun resolveForMachine(callerClaims: UserTokenClaims, targetMembershipId: String, tenantId: String): AccessContext
}
