package com.tisseria.iam.application.workflow

import java.util.Base64

internal object JwtPayloadIdentifiers {
  private val CLAIM_KEYS = listOf("sub", "username", "cognito:username", "email", "preferred_username")

  fun extract(accessToken: String): Set<String> {
    val parts = accessToken.split('.')
    if (parts.size != 3) {
      return emptySet()
    }
    val payload =
      try {
        String(Base64.getUrlDecoder().decode(parts[1]), Charsets.UTF_8)
      } catch (_: IllegalArgumentException) {
        return emptySet()
      }
    val identifiers = linkedSetOf<String>()
    CLAIM_KEYS.forEach { key ->
      val match = Regex(""""${Regex.escape(key)}"\s*:\s*"([^"]+)"""").find(payload)
      val value = match?.groupValues?.getOrNull(1)?.trim()
      if (!value.isNullOrEmpty()) {
        identifiers.add(value)
      }
    }
    return identifiers
  }

  fun subject(accessToken: String): String? {
    val parts = accessToken.split('.')
    if (parts.size != 3) return null
    val payload =
      try {
        String(Base64.getUrlDecoder().decode(parts[1]), Charsets.UTF_8)
      } catch (_: IllegalArgumentException) {
        return null
      }
    return Regex(""""sub"\s*:\s*"([^"]+)"""").find(payload)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
  }
}
