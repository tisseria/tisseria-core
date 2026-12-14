package com.tisseria.iam.domain.model

/** Session caller for the product of the access token. The Cognito subject stays out of this view. */
data class AuthenticatedUser(
    val authenticated: Boolean,
    val membershipId: String?,
    val preferredUsername: String?,
    val email: String?,
    val username: String?,
    val productCode: String,
    val membershipUsername: String? = null,
    val firstName: String? = null,
    val lastName: String? = null,
)
