package com.tisseria.iam.lib.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties("tisseria.security")
data class TisseriaSecurityProperties(
  val productId: String = "",
  val jwt: Jwt = Jwt(),
  val account: Account = Account(),
) {
  data class Account(
    val gatewayBaseUrl: String = "",
  )
  data class Jwt(
    val mode: JwtMode = JwtMode.TISSERIA_INTERNAL,
    val issuerUri: String = "",
    val jwkSetUri: String = "",
    val audience: String = "",
    val allowedClientIds: List<String> = emptyList(),
    val mint: Mint = Mint(),
  ) {
    data class Mint(
      val enabled: Boolean = false,
      val issuerUri: String = "",
      val signingPrivateKeyPem: String = "",
      val signingPrivateKeyBase64: String = "",
      val signingPrivateKeyLocation: String = "",
      val accessTtlSeconds: Long = 900,
      val keyId: String = "tisseria-internal-1",
    ) {
      fun ready(): Boolean =
        enabled &&
          issuerUri.isNotBlank() &&
          (
            signingPrivateKeyPem.isNotBlank() ||
              signingPrivateKeyBase64.isNotBlank() ||
              signingPrivateKeyLocation.isNotBlank()
            )
    }

    fun decoderReady(): Boolean = issuerUri.isNotBlank() && jwkSetUri.isNotBlank()
  }
}

enum class JwtMode {
  TISSERIA_INTERNAL,
  EDGE_COGNITO,
}