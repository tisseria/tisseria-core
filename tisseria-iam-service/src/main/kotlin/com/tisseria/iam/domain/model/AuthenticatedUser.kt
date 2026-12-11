package com.tisseria.iam.domain.model

/** Identité issue des claims Cognito mappés dans [com.tisseria.iam.infra.security.JwtClaimMappings]. */
data class AuthenticatedUser(
    val authenticated: Boolean,
    val userId: String,
    val preferredUsername: String?,
    val email: String?,
    val username: String?,
    val productCode: String,
    val membershipUsername: String? = null,
)