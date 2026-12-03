package com.tisseria.iam.config

import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.JwtDecoder

/**
 * Remplace [com.tisseria.iam.infra.config.CognitoJwtDecoderConfig] en IT (pas de JWKS Cognito réel).
 * Les scénarios assertent l’auth via [org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt]
 * sur la même [com.tisseria.iam.infra.config.IamSecurityConfig] que la prod (integration-stack.md).
 */
@TestConfiguration
class IntegrationJwtTestConfiguration {

  @Bean
  @org.springframework.context.annotation.Primary
  fun jwtDecoder(): JwtDecoder =
    JwtDecoder { token ->
      Jwt.withTokenValue(token)
        .header("alg", "none")
        .subject("integration-placeholder")
        .claim("token_use", "access")
        .build()
    }
}