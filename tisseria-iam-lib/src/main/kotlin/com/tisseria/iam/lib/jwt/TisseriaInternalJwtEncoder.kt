package com.tisseria.iam.lib.jwt

import com.nimbusds.jose.jwk.JWKSet
import com.nimbusds.jose.jwk.RSAKey
import com.nimbusds.jose.jwk.source.ImmutableJWKSet
import com.nimbusds.jose.proc.SecurityContext
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.JwtClaimsSet
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.oauth2.jwt.JwtEncoder
import org.springframework.security.oauth2.jwt.JwtEncoderParameters
import org.springframework.security.oauth2.jwt.JwtValidators
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder
import java.util.UUID

class TisseriaInternalJwtEncoder(
  private val issuer: String,
  private val rsaKey: RSAKey,
  private val accessTtlSeconds: Long,
) {
  private val encoder: JwtEncoder =
    NimbusJwtEncoder(
      ImmutableJWKSet<SecurityContext>(JWKSet(rsaKey)),
    )
  private val decoder: JwtDecoder =
    NimbusJwtDecoder.withPublicKey(rsaKey.toRSAPublicKey()).build().also {
      it.setJwtValidator(JwtValidators.createDefaultWithIssuer(issuer))
    }

  fun decode(token: String): Jwt? =
    try {
      decoder.decode(token)
    } catch (_: Exception) {
      null
    }

  fun mint(request: InternalAccessTokenMintRequest): String {
    require(request.subject.isNotBlank()) { "subject is required" }
    require(request.productId.isNotBlank()) { "productId is required" }
    require(request.clientId.isNotBlank()) { "clientId is required" }
    val productId = request.productId.trim().lowercase()
    val expiresAt = request.issuedAt.plusSeconds(accessTtlSeconds.coerceAtLeast(60))
    val claimsBuilder =
      JwtClaimsSet.builder()
        .issuer(issuer)
        .subject(request.subject.trim())
        .issuedAt(request.issuedAt)
        .expiresAt(expiresAt)
        .id(UUID.randomUUID().toString())
        .claim(TisseriaJwtClaimNames.TOKEN_USE, "access")
        .claim(TisseriaJwtClaimNames.PRODUCT_ID, productId)
        .claim(TisseriaJwtClaimNames.CLIENT_ID, request.clientId.trim())
        .claim(TisseriaJwtClaimNames.CALLER_TYPE, request.callerType.trim().uppercase())
    request.userId?.trim()?.takeIf { it.isNotEmpty() }?.let {
      claimsBuilder.claim(TisseriaJwtClaimNames.USER_ID, it)
    }
    request.tenantId?.trim()?.takeIf { it.isNotEmpty() }?.let {
      claimsBuilder.claim(TisseriaJwtClaimNames.TENANT_ID, it)
    }
    if (request.scopes.isNotEmpty()) {
      claimsBuilder.claim("scope", request.scopes.joinToString(" "))
    }
    return encoder.encode(JwtEncoderParameters.from(claimsBuilder.build())).tokenValue
  }

  fun publicJwkSetJson(): String = JWKSet(rsaKey.toPublicJWK()).toString(false)

  companion object {
    fun create(
      issuer: String,
      signingPrivateKeyPem: String,
      accessTtlSeconds: Long,
      keyId: String,
    ): TisseriaInternalJwtEncoder {
      val rsaKey = RsaKeyMaterial.rsaKeyFromPrivatePem(signingPrivateKeyPem, keyId)
      return TisseriaInternalJwtEncoder(issuer.trim(), rsaKey, accessTtlSeconds)
    }
  }
}