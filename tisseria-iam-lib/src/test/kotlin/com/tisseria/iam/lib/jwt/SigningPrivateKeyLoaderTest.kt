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
  fun `resolves parent local-secrets when cwd is a module directory`(@TempDir tempDir: Path) {
    val pem = generateRsaPrivatePem()
    val secretsDir = tempDir.resolve(".local-secrets")
    Files.createDirectories(secretsDir)
    val keyName = "loader-test-only.pem"
    Files.writeString(secretsDir.resolve(keyName), pem)
    val moduleDir = tempDir.resolve("tisseria-api-gateway")
    Files.createDirectories(moduleDir)
    val previous = System.getProperty("user.dir")
    try {
      System.setProperty("user.dir", moduleDir.toAbsolutePath().toString())
      val resolved =
        SigningPrivateKeyLoader.resolve(
          pem = "",
          location = "file:../.local-secrets/$keyName",
        )
      assertThat(resolved).isEqualTo(pem.trim())
    } finally {
      System.setProperty("user.dir", previous)
    }
  }

  @Test
  fun `base64 pkcs8 produces a mintable pem`() {
    val pem = generateRsaPrivatePem()
    val der =
      pem
        .lineSequence()
        .filter { !it.startsWith("-----") }
        .joinToString("")
    val resolved =
      SigningPrivateKeyLoader.resolve(
        pem = "",
        base64Pkcs8 = der,
        location = "",
      )
    val encoder =
      TisseriaInternalJwtEncoder.create(
        issuer = "https://issuer.test",
        signingPrivateKeyPem = resolved,
        accessTtlSeconds = 60,
        keyId = "k1",
      )
    assertThat(encoder.publicJwkSetJson()).contains("\"kid\":\"k1\"")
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