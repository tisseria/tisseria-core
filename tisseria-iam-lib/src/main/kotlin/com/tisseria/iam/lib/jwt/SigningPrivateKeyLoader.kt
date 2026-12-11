package com.tisseria.iam.lib.jwt

import org.springframework.core.io.DefaultResourceLoader
import org.springframework.core.io.Resource
import org.springframework.util.StreamUtils
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.Base64

object SigningPrivateKeyLoader {
  fun resolve(
    pem: String,
    base64Pkcs8: String = "",
    location: String = "",
  ): String {
    if (pem.isNotBlank()) {
      return normalizeInline(pem)
    }
    if (base64Pkcs8.isNotBlank()) {
      return pkcs8Base64ToPem(base64Pkcs8)
    }
    require(location.isNotBlank()) {
      "Set tisseria.security.jwt.mint.signing-private-key-base64 (env TISSERIA_INTERNAL_JWT_SIGNING_PRIVATE_KEY_BASE64), " +
        "signing-private-key-pem, or signing-private-key-location"
    }
    val trimmed = location.trim()
    val loader = DefaultResourceLoader()
    val resource = loader.getResource(trimmed)
    if (resource.exists()) {
      return normalizeInline(read(resource))
    }
    val fileCandidates = fileCandidates(trimmed)
    for (candidate in fileCandidates) {
      if (Files.isRegularFile(candidate)) {
        return normalizeInline(Files.readString(candidate, StandardCharsets.UTF_8))
      }
    }
    error(
      buildString {
        append("Signing private key not found at '$trimmed'")
        append(" (resolved: ${resource.description}")
        if (fileCandidates.isNotEmpty()) {
          append("; tried: ")
          append(fileCandidates.joinToString(", ") { it.toAbsolutePath().toString() })
        }
        append(")")
      },
    )
  }

  /**
   * Accepte un PEM complet ou une seule ligne PKCS#8 base64 (sans en-têtes BEGIN/END).
   */
  fun normalizeInline(value: String): String {
    val trimmed = value.trim()
    if (trimmed.contains("BEGIN")) {
      return trimmed
    }
    if (looksLikeBase64Pkcs8(trimmed)) {
      return pkcs8Base64ToPem(trimmed)
    }
    return trimmed
  }

  fun pkcs8Base64ToPem(base64Pkcs8: String): String {
    val compact = base64Pkcs8.trim().replace("\\s".toRegex(), "")
    require(compact.isNotEmpty()) { "signing private key base64 is empty" }
    val der =
      try {
        Base64.getDecoder().decode(compact)
      } catch (_: IllegalArgumentException) {
        error("signing private key base64 is not valid Base64")
      }
    require(der.isNotEmpty()) { "signing private key base64 decodes to empty bytes" }
    val body = Base64.getEncoder().encodeToString(der).chunked(64).joinToString("\n")
    return "-----BEGIN PRIVATE KEY-----\n$body\n-----END PRIVATE KEY-----"
  }

  private fun looksLikeBase64Pkcs8(value: String): Boolean {
    if (value.length < 80) {
      return false
    }
    return value.all { it.isLetterOrDigit() || it == '+' || it == '/' || it == '=' }
  }

  private fun fileCandidates(location: String): List<Path> {
    if (!location.startsWith("file:", ignoreCase = true)) {
      return emptyList()
    }
    val relative = location.removePrefix("file:").trim().removePrefix("/")
    if (relative.isEmpty()) {
      return emptyList()
    }
    val cwd = Paths.get(System.getProperty("user.dir")).toAbsolutePath().normalize()
    val configured = cwd.resolve(relative).normalize()
    val candidates = linkedSetOf(configured)
    val fileName = Paths.get(relative).fileName?.toString().orEmpty()
    if (fileName.isNotEmpty()) {
      candidates.add(cwd.resolve(".local-secrets").resolve(fileName))
      candidates.add(cwd.parent.resolve(".local-secrets").resolve(fileName))
      candidates.add(cwd.resolve("..").resolve(".local-secrets").resolve(fileName).normalize())
    }
    return candidates.toList()
  }

  private fun read(resource: Resource): String =
    resource.inputStream.use {
      StreamUtils.copyToString(it, StandardCharsets.UTF_8).trim()
    }
}