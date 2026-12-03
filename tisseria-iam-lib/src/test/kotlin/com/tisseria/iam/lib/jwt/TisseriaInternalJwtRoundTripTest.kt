package com.tisseria.iam.lib.jwt

import com.tisseria.iam.lib.config.JwtMode
import com.tisseria.iam.lib.config.TisseriaSecurityProperties
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.springframework.security.oauth2.jwt.JwtDecoder
import java.nio.file.Files
import java.nio.file.Path
import java.security.KeyPairGenerator

class TisseriaInternalJwtRoundTripTest {

  @Test
  fun `minted internal jwt is decoded with product claim`(@TempDir tempDir: Path) {
    val pem = generateRsaPrivatePem()
    val encoder =
      TisseriaInternalJwtEncoder.create(
        issuer = "https://identity.tisseria.local",
        signingPrivateKeyPem = pem,
        accessTtlSeconds = 600,
        keyId = "test-key-1",
      )
    val jwksPath = tempDir.resolve("jwks.json")
    Files.writeString(jwksPath, encoder.publicJwkSetJson())
    val decoder =
      TisseriaJwtDecoderBuilder.build(
        TisseriaSecurityProperties(
          productId = "tisseria",
          jwt =
            TisseriaSecurityProperties.Jwt(
              mode = JwtMode.TISSERIA_INTERNAL,
              issuerUri = "https://identity.tisseria.local",
              jwkSetUri = "file:${jwksPath.toAbsolutePath()}",
            ),
        ),
      )
    val token =
      encoder.mint(
        InternalAccessTokenMintRequest(
          subject = "cognito-sub-1",
          productId = "tisseria",
          clientId = "human-client",
          callerType = "H2M",
          userId = "user-uuid",
        ),
      )
    val decoded = decoder.decode(token)
    assertThat(decoded.subject).isEqualTo("cognito-sub-1")
    assertThat(decoded.getClaimAsString("product_id")).isEqualTo("tisseria")
    assertThat(decoded.getClaimAsString("client_id")).isEqualTo("human-client")
    assertThat(decoded.getClaimAsString("token_use")).isEqualTo("access")
  }

  private fun generateRsaPrivatePem(): String {
    val generator = KeyPairGenerator.getInstance("RSA")
    generator.initialize(2048)
    val keyPair = generator.generateKeyPair()
    val privateKeyBytes = keyPair.private.encoded
    val base64 = java.util.Base64.getEncoder().encodeToString(privateKeyBytes)
    val body = base64.chunked(64).joinToString("\n")
    return "-----BEGIN PRIVATE KEY-----\n$body\n-----END PRIVATE KEY-----"
  }
}