package com.tisseria.iam.lib.jwt

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.security.KeyPairGenerator

class SigningPrivateKeyLoaderTest {

  @Test
  fun `inline pem takes precedence over location`(@TempDir tempDir: Path) {
    val inline = generateRsaPrivatePem()
    val other = generateRsaPrivatePem()
    val keyFile = tempDir.resolve("key.pem")
    Files.writeString(keyFile, other)
    val resolved =
      SigningPrivateKeyLoader.resolve(
        pem = inline,
        location = "file:${keyFile.toAbsolutePath()}",
      )
    assertThat(resolved).isEqualTo(inline.trim())
  }

  @Test
  fun `loads pem from file location`(@TempDir tempDir: Path) {
    val pem = generateRsaPrivatePem()
    val keyFile = tempDir.resolve("key.pem")
    Files.writeString(keyFile, pem)
    val resolved =
      SigningPrivateKeyLoader.resolve(
        pem = "",
        location = "file:${keyFile.toAbsolutePath()}",
      )
    assertThat(resolved).isEqualTo(pem.trim())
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