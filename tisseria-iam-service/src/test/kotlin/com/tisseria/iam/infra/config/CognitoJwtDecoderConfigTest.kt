package com.tisseria.iam.infra.config

import com.tisseria.iam.lib.config.TisseriaSecurityProperties
import com.tisseria.iam.lib.jwt.InternalAccessTokenMintRequest
import com.tisseria.iam.lib.jwt.TisseriaInternalJwtEncoder
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.security.KeyPairGenerator
import java.util.Base64

class CognitoJwtDecoderConfigTest {

  @Test
  fun `an internal token minted for another product decodes in IAM`(@TempDir dir: Path) {
    val encoder = encoder()
    val jwks = dir.resolve("jwks.json")
    Files.writeString(jwks, encoder.publicJwkSetJson())
    val decoder =
      CognitoJwtDecoderConfig().iamJwtDecoder(
        CognitoProperties(issuerUri = "https://cognito.example"),
        TisseriaSecurityProperties(
          productId = "tisseria",
          jwt = TisseriaSecurityProperties.Jwt(issuerUri = ISSUER, jwkSetUri = jwks.toUri().toString()),
        ),
      )
    val token =
      encoder.mint(
        InternalAccessTokenMintRequest(
          subject = "subject-1",
          productId = "escalia",
          clientId = "client-1",
          callerType = "H2M",
          tenantId = "TXD-N-3Z",
        ),
      )

    val jwt = decoder.decode(token)

    assertThat(jwt.getClaimAsString("product_id")).isEqualTo("escalia")
    assertThat(jwt.getClaimAsString("tenant_id")).isEqualTo("TXD-N-3Z")
  }

  private fun encoder(): TisseriaInternalJwtEncoder {
    val generator = KeyPairGenerator.getInstance("RSA")
    generator.initialize(2048)
    val pem =
      "-----BEGIN PRIVATE KEY-----\n" +
        Base64.getEncoder().encodeToString(generator.generateKeyPair().private.encoded).chunked(64).joinToString("\n") +
        "\n-----END PRIVATE KEY-----"
    return TisseriaInternalJwtEncoder.create(
      issuer = ISSUER,
      signingPrivateKeyPem = pem,
      accessTtlSeconds = 600,
      keyId = "test-key",
    )
  }

  private companion object {
    const val ISSUER = "https://identity.test"
  }
}
