package com.tisseria.iam.domain.model

data class UserTokenClaims(
    val subject: String,
    val preferredUsername: String?,
    val email: String?,
    val username: String?,
    val tokenUse: String,
    val clientId: String?,
    /** Claim interne Tisseria `user_id` (= membershipId) lorsque la gateway l'a résolu. */
    val membershipId: String? = null,
    val scopes: List<String> = emptyList(),
    val issuedAt: java.time.Instant? = null,
    val expiresAt: java.time.Instant? = null,
    /** Claim interne `product_id`, lorsque la passerelle a minté le jeton pour le produit de l'hôte. */
    val productId: String? = null,
)