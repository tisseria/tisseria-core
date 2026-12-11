package com.tisseria.iam.infra.security

import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.oauth2.jwt.JwtException

/**
 * Accepte les jetons Cognito (login / auth) et les jetons internes Tisseria (mint gateway).
 */
class CompositeJwtDecoder(
  private val cognito: JwtDecoder,
  private val internal: JwtDecoder?,
) : JwtDecoder {

  override fun decode(token: String): Jwt {
    if (internal != null) {
      try {
        return internal.decode(token)
      } catch (_: JwtException) {
        // Fall through to Cognito.
      }
    }
    return cognito.decode(token)
  }
}