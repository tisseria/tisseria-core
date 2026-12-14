package com.tisseria.iam.domain.model

import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException

/** Email and phone accepted when a person is created. */
object ContactRules {
  private val EMAIL = Regex("^[a-z0-9._%+-]+@[a-z0-9.-]+\\.[a-z]{2,}$")

  fun email(value: String): String {
    val normalized = value.trim().lowercase()
    if (!EMAIL.matches(normalized)) {
      throw IamException(IamErrorCode.INVALID_REQUEST, "email must be a full address such as andre@exemple.com")
    }
    return normalized
  }

  /**
   * Empty stays empty. A 10-digit North American number becomes +1. An explicit international
   * number stays E.164. +4381111111 is rejected: the country code is missing.
   */
  fun phone(value: String?): String? {
    val raw = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val normalized = normalizePhone(raw)
      ?: throw IamException(IamErrorCode.INVALID_REQUEST, "phoneNumber must be a valid number such as +1 438 111 1111")
    return normalized
  }

  fun normalizePhone(raw: String): String? {
    val compact = raw.filter { it.isDigit() || it == '+' }
    if (compact.count { it == '+' } > 1 || (compact.contains('+') && !compact.startsWith('+'))) return null
    val digits = compact.filter { it.isDigit() }
    val body = when {
      // +4381111111 is a national number with a plus stuck in front, not a country code.
      compact.startsWith('+') && digits.length == 10 && digits[0] in '2'..'9' -> return null
      compact.startsWith('+') -> digits
      digits.length == 10 && digits[0] in '2'..'9' -> "1$digits"
      digits.length == 11 && digits[0] == '1' && digits[1] in '2'..'9' -> digits
      else -> return null
    }
    if (body.length !in 8..15 || body[0] !in '1'..'9') return null
    if (body[0] == '1' && (body.length != 11 || body[1] !in '2'..'9')) return null
    return "+$body"
  }
}
