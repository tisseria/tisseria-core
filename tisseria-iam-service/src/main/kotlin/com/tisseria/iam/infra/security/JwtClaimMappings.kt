package com.tisseria.iam.infra.security

import com.tisseria.iam.domain.model.UserTokenClaims
import com.tisseria.iam.lib.jwt.TisseriaJwtClaimNames
import org.springframework.security.oauth2.jwt.Jwt

fun Jwt.toUserTokenClaims(): UserTokenClaims =
    UserTokenClaims(
        subject = subject.orEmpty(),
        preferredUsername = getClaimAsString(CognitoJwtClaims.PREFERRED_USERNAME),
        email = getClaimAsString(CognitoJwtClaims.EMAIL),
        username = getClaimAsString(CognitoJwtClaims.USERNAME),
        tokenUse = getClaimAsString(CognitoJwtClaims.TOKEN_USE).orEmpty(),
        clientId = getClaimAsString(CognitoJwtClaims.CLIENT_ID),
        membershipId = getClaimAsString(TisseriaJwtClaimNames.USER_ID),
        issuedAt = issuedAt,
        expiresAt = expiresAt,
        productId = getClaimAsString(TisseriaJwtClaimNames.PRODUCT_ID),
        scopes =
            getClaimAsString(CognitoJwtClaims.SCOPE)
                ?.split(' ')
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?: emptyList(),
    )

fun Jwt.principalName(): String =
    toUserTokenClaims().let { claims ->
        claims.preferredUsername
            ?: claims.email
            ?: claims.username
            ?: claims.subject
    }

internal fun Jwt.getClaimAsString(name: String): String? {
    val value = claims[name] ?: return null
    return value.toString().takeIf { it.isNotBlank() }
}