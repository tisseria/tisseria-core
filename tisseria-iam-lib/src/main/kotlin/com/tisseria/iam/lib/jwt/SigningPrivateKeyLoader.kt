package com.tisseria.iam.lib.jwt

import org.springframework.core.io.DefaultResourceLoader
import org.springframework.util.StreamUtils
import java.nio.charset.StandardCharsets

object SigningPrivateKeyLoader {
  fun resolve(pem: String, location: String): String {
    if (pem.isNotBlank()) {
      return pem.trim()
    }
    require(location.isNotBlank()) {
      "Set tisseria.security.jwt.mint.signing-private-key-location (file: or classpath:) " +
        "or tisseria.security.jwt.mint.signing-private-key-pem"
    }
    val resource = DefaultResourceLoader().getResource(location.trim())
    require(resource.exists()) {
      "Signing private key not found at '$location' (resolved: ${resource.description})"
    }
    return resource.inputStream.use {
      StreamUtils.copyToString(it, StandardCharsets.UTF_8).trim()
    }
  }
}