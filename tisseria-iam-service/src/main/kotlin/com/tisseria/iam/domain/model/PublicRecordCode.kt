package com.tisseria.iam.domain.model

/**
 * Public codes stored as membershipId (M…) and tenantId (T…).
 * Alphabet is Crockford base32 without I, L, O and U, so codes stay readable.
 * New membership and tenant codes are MXX-X-XX and TXX-X-XX. Legacy identifiers
 * (MXXX-XXXX-XXX, local, tnt-…) remain stored and accepted.
 */
object PublicRecordCode {
  const val ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"
  const val MEMBERSHIP_PAYLOAD_LENGTH = 5
  const val TENANT_PAYLOAD_LENGTH = 5
  const val MEMBERSHIP_PREFIX = 'M'
  const val TENANT_PREFIX = 'T'
  private val SYMBOL = "[0-9A-HJKMNP-TV-Z]"
  private val GROUPED = "$SYMBOL{2}-$SYMBOL-$SYMBOL{2}"
  val MEMBERSHIP = Regex("^$MEMBERSHIP_PREFIX$GROUPED$")
  val TENANT = Regex("^$TENANT_PREFIX$GROUPED$")

  fun membership(payload: String): String = format(MEMBERSHIP_PREFIX, payload)

  fun tenant(payload: String): String = format(TENANT_PREFIX, payload)

  fun format(prefix: Char, payload: String): String {
    val length = payloadLength(prefix)
    require(payload.length == length && payload.all { it in ALPHABET }) {
      "payload must be $length Crockford symbols"
    }
    require(prefix == MEMBERSHIP_PREFIX || prefix == TENANT_PREFIX) { "prefix must be M or T" }
    return "$prefix${payload.substring(0, 2)}-${payload.substring(2, 3)}-${payload.substring(3, length)}"
  }

  fun fromIndex(prefix: Char, index: Int): String {
    require(index >= 0) { "index must not be negative" }
    val length = payloadLength(prefix)
    val base = ALPHABET.length
    var value = index
    val chars = CharArray(length)
    for (position in length - 1 downTo 0) {
      chars[position] = ALPHABET[value % base]
      value /= base
    }
    return format(prefix, String(chars))
  }

  fun isMembership(value: String): Boolean = MEMBERSHIP.matches(value)

  fun isTenant(value: String): Boolean = TENANT.matches(value)

  private fun payloadLength(prefix: Char): Int =
    when (prefix) {
      MEMBERSHIP_PREFIX -> MEMBERSHIP_PAYLOAD_LENGTH
      TENANT_PREFIX -> TENANT_PAYLOAD_LENGTH
      else -> throw IllegalArgumentException("prefix must be M or T")
    }
}
