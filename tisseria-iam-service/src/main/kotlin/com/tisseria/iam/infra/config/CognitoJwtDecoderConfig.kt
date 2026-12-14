package com.tisseria.iam.infra.config

import com.tisseria.iam.infra.security.CompositeJwtDecoder
import com.tisseria.iam.infra.security.toUserTokenClaims
import com.tisseria.iam.lib.config.JwtMode
import com.tisseria.iam.lib.config.TisseriaSecurityProperties
import com.tisseria.iam.lib.jwt.TisseriaJwtDecoderBuilder
import org.springframework.boot.autoconfigure.AutoConfigureBefore
import org.springframework.boot.context.properties.EnableConfigurationProperties
import com.tisseria.iam.lib.autoconfigure.TisseriaSecurityAutoConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Primary
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator
import org.springframework.security.oauth2.core.OAuth2Error
import org.springframework.security.oauth2.core.OAuth2TokenValidator
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.oauth2.jwt.JwtValidators
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder

@Configuration
@AutoConfigureBefore(TisseriaSecurityAutoConfiguration::class)
@EnableConfigurationProperties(CognitoProperties::class, TisseriaSecurityProperties::class)
@org.springframework.validation.annotation.Validated
class CognitoJwtDecoderConfig {

  @Bean
  @Primary
  fun iamJwtDecoder(
    cognitoProperties: CognitoProperties,
    tisseriaProperties: TisseriaSecurityProperties,
  ): JwtDecoder {
    val cognito = cognitoJwtDecoder(cognitoProperties)
    val internal =
      if (tisseriaProperties.jwt.decoderReady()) {
        // IAM serves every product: an internal token minted for escalia must decode here too.
        val internalProps =
          tisseriaProperties.copy(
            productId = "",
            jwt =
              tisseriaProperties.jwt.copy(
                mode = JwtMode.TISSERIA_INTERNAL,
              ),
          )
        TisseriaJwtDecoderBuilder.build(internalProps)
      } else {
        null
      }
    return CompositeJwtDecoder(cognito, internal)
  }

  private fun cognitoJwtDecoder(properties: CognitoProperties): JwtDecoder {
    val decoder =
      NimbusJwtDecoder
        .withJwkSetUri("${properties.issuerUri.trimEnd('/')}/.well-known/jwks.json")
        .build()
    decoder.setJwtValidator(delegatingValidator(properties))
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