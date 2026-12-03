package com.tisseria.iam.infra.security

/**
 * Claims Cognito access token lus par IAM (aligné read_attributes Terraform + mapping unique).
 */
object CognitoJwtClaims {
  const val SUB = "sub"
  const val PREFERRED_USERNAME = "preferred_username"
  const val EMAIL = "email"
  const val USERNAME = "username"
  const val TOKEN_USE = "token_use"
  const val CLIENT_ID = "client_id"
  const val SCOPE = "scope"
}