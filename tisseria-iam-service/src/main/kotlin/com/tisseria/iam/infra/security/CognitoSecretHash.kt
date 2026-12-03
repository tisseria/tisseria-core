package com.tisseria.iam.infra.security

import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

object CognitoSecretHash {
  fun forUser(clientId: String, clientSecret: String, username: String): String {
    val mac = Mac.getInstance("HmacSHA256")
    mac.init(SecretKeySpec(clientSecret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
    val digest = mac.doFinal((username + clientId).toByteArray(Charsets.UTF_8))
    return Base64.getEncoder().encodeToString(digest)
  }
}