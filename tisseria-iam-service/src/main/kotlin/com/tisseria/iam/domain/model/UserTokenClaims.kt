package com.tisseria.iam.domain.model

data class UserTokenClaims(
    val subject: String,
    val preferredUsername: String?,
    val email: String?,
    val username: String?,
    val tokenUse: String,
    val clientId: String?,
    val scopes: List<String> = emptyList(),
    val issuedAt: java.time.Instant? = null,
    val expiresAt: java.time.Instant? = null,
)