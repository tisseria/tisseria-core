package com.tisseria.iam.lib.jwt

import com.nimbusds.jose.jwk.JWKSet
import com.nimbusds.jose.jwk.RSAKey
import com.tisseria.iam.lib.config.JwtMode
import com.tisseria.iam.lib.config.TisseriaSecurityProperties
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator
import org.springframework.security.oauth2.core.OAuth2Error
import org.springframework.security.oauth2.core.OAuth2TokenValidator
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.oauth2.jwt.JwtValidators
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import java.net.URI
import java.nio.file.Files
import java.nio.file.Paths

object TisseriaJwtDecoderBuilder {

  fun build(properties: TisseriaSecurityProperties): JwtDecoder {
    val jwt = properties.jwt
    require(jwt.decoderReady()) {
      "tisseria.security.jwt.issuer-uri and jwk-set-uri are required"
    }
    val decoder = nimbusDecoder(jwt.jwkSetUri.trim())
    decoder.setJwtValidator(delegatingValidator(properties))
    return decoder
  }

  private fun nimbusDecoder(jwkSetUri: String): NimbusJwtDecoder =
    when {
      jwkSetUri.startsWith("file:") -> {
        val path = Paths.get(URI(jwkSetUri))
        val json = Files.readString(path)
        val rsaKey = JWKSet.parse(json).keys.first() as RSAKey
        NimbusJwtDecoder.withPublicKey(rsaKey.toRSAPublicKey()).build()
      }
      else -> NimbusJwtDecoder.withJwkSetUri(jwkSetUri).build()
    }

  private fun delegatingValidator(properties: TisseriaSecurityProperties): OAuth2TokenValidator<Jwt> {
    val jwt = properties.jwt
    val issuerValidator = JwtValidators.createDefaultWithIssuer(jwt.issuerUri.trim())
    val claimValidator = claimValidator(properties)
    return DelegatingOAuth2TokenValidator(issuerValidator, claimValidator)
  }

  private fun claimValidator(properties: TisseriaSecurityProperties): OAuth2TokenValidator<Jwt> =
    OAuth2TokenValidator { token ->
      val failures = mutableListOf<OAuth2Error>()
      val tokenUse = token.getClaimAsString(TisseriaJwtClaimNames.TOKEN_USE)
      if (tokenUse != "access") {
        failures.add(OAuth2Error("invalid_token", "token_use must be access", null))
      }
      if (token.expiresAt == null) {
        failures.add(OAuth2Error("invalid_token", "exp is required", null))
      }
      if (token.subject.isNullOrBlank()) {
        failures.add(OAuth2Error("invalid_token", "sub is required", null))
      }
      val audience = properties.jwt.audience.trim()
      if (audience.isNotEmpty()) {
        val audiences = token.audience.orEmpty()
        if (!audiences.contains(audience)) {
          failures.add(OAuth2Error("invalid_token", "audience mismatch", null))
        }
      }
      when (properties.jwt.mode) {
        JwtMode.TISSERIA_INTERNAL -> validateInternal(token, properties, failures)
        JwtMode.EDGE_COGNITO -> validateCognitoEdge(token, properties, failures)
      }
      if (failures.isEmpty()) {
        OAuth2TokenValidatorResult.success()
      } else {
        OAuth2TokenValidatorResult.failure(failures.first())
      }
    }

  private fun validateInternal(
    token: Jwt,
    properties: TisseriaSecurityProperties,
    failures: MutableList<OAuth2Error>,
  ) {
    val expectedProduct = properties.productId.trim().lowercase()
    if (expectedProduct.isNotEmpty()) {
      val productId = token.getClaimAsString(TisseriaJwtClaimNames.PRODUCT_ID)?.trim()?.lowercase()
      if (productId != expectedProduct) {
        failures.add(OAuth2Error("invalid_token", "product_id mismatch", null))
      }
    }
    val clientId = token.getClaimAsString(TisseriaJwtClaimNames.CLIENT_ID)?.trim().orEmpty()
    if (clientId.isEmpty()) {
      failures.add(OAuth2Error("invalid_token", "client_id is required", null))
    }
    val callerType = token.getClaimAsString(TisseriaJwtClaimNames.CALLER_TYPE)?.trim().orEmpty()
    if (callerType !in setOf("H2M", "M2M")) {
      failures.add(OAuth2Error("invalid_token", "caller_type is invalid", null))
    }
  }

  private fun validateCognitoEdge(
    token: Jwt,
    properties: TisseriaSecurityProperties,
    failures: MutableList<OAuth2Error>,
  ) {
    val clientId =
      token.getClaimAsString("client_id")?.trim()
        ?: token.getClaimAsString("azp")?.trim()
        ?: ""
    if (clientId.isEmpty()) {
      failures.add(OAuth2Error("invalid_token", "client_id is required", null))
    }
    val allowlist = properties.jwt.allowedClientIds.map { it.trim() }.filter { it.isNotEmpty() }
    if (allowlist.isNotEmpty() && clientId !in allowlist) {
      failures.add(OAuth2Error("invalid_token", "client_id not allowed", null))
    }
  }
}