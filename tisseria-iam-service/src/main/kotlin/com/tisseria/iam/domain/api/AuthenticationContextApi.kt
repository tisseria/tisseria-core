package com.tisseria.iam.domain.api

import com.tisseria.iam.domain.model.AuthenticatedUser
import com.tisseria.iam.domain.model.UserTokenClaims

interface AuthenticationContextApi {
    fun resolveFromTokenClaims(claims: UserTokenClaims, tenantId: String? = null): AuthenticatedUser
}