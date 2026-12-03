package com.tisseria.iam.infra.config

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator
import org.springframework.security.oauth2.core.OAuth2Error
import org.springframework.security.oauth2.core.OAuth2TokenValidator
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.oauth2.jwt.JwtValidators
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import com.tisseria.iam.infra.security.toUserTokenClaims

/**
 * Issuer pool Cognito, `token_use=access`, `client_id` présent dans `human-clients` si non vide.
 */
@Configuration
@EnableConfigurationProperties(CognitoProperties::class)
@org.springframework.validation.annotation.Validated
class CognitoJwtDecoderConfig {

  @Bean
  @ConditionalOnMissingBean(JwtDecoder::class)
  fun cognitoJwtDecoder(properties: CognitoProperties): JwtDecoder {
    val decoder =
      NimbusJwtDecoder
        .withJwkSetUri("${properties.issuerUri.trimEnd('/')}/.well-known/jwks.json")
        .build()
    decoder.setJwtValidator(
      delegatingValidator(properties),
    )
    return decoder
  }

  private fun delegatingValidator(properties: CognitoProperties): OAuth2TokenValidator<Jwt> {
    val issuerValidator = JwtValidators.createDefaultWithIssuer(properties.issuerUri)
    val cognitoClaimsValidator = cognitoAccessTokenValidator(properties)
    return DelegatingOAuth2TokenValidator(issuerValidator, cognitoClaimsValidator)
  }

  private fun cognitoAccessTokenValidator(properties: CognitoProperties): OAuth2TokenValidator<Jwt> =
    OAuth2TokenValidator { jwt ->
      val failures = mutableListOf<OAuth2Error>()
      val claims = jwt.toUserTokenClaims()
      if (claims.tokenUse != "access") {
        failures.add(OAuth2Error("invalid_token", "JWT token_use must be access", null))
      }
      val registered =
        (properties.humanClients.keys + properties.machineClients.keys)
          .map { it.trim() }
          .filter { it.isNotEmpty() }
          .toSet()
      if (registered.isNotEmpty()) {
        val clientId = claims.clientId?.trim().orEmpty()
        if (clientId.isEmpty() || clientId !in registered) {
          failures.add(OAuth2Error("invalid_token", "JWT client_id is not a registered app client", null))
        }
      }
      if (jwt.expiresAt == null) {
        failures.add(OAuth2Error("invalid_token", "JWT must contain exp", null))
      }
      if (jwt.subject.isNullOrBlank()) {
        failures.add(OAuth2Error("invalid_token", "JWT must contain sub", null))
      }
      if (failures.isEmpty()) {
        OAuth2TokenValidatorResult.success()
      } else {
        OAuth2TokenValidatorResult.failure(failures.first())
      }
    }
}