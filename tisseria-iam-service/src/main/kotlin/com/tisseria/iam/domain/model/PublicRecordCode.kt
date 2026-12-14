package com.tisseria.iam.domain.model

/**
 * Public codes stored as membershipId (M…) and tenantId (T…).
 * Alphabet is Crockford base32 without I, L, O and U, so codes stay readable.
 * A new tenant is TXX-X-XX. A membership stays MXXX-XXXX-XXX. Legacy tenant ids such as local remain stored.
 */
object PublicRecordCode {
  const val ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"
  const val MEMBERSHIP_PAYLOAD_LENGTH = 10
  const val TENANT_PAYLOAD_LENGTH = 5
  const val MEMBERSHIP_PREFIX = 'M'
  const val TENANT_PREFIX = 'T'
  private val SYMBOL = "[0-9A-HJKMNP-TV-Z]"
  val MEMBERSHIP = Regex("^$MEMBERSHIP_PREFIX$SYMBOL{3}-$SYMBOL{4}-$SYMBOL{3}$")
  val TENANT = Regex("^$TENANT_PREFIX$SYMBOL{2}-$SYMBOL-$SYMBOL{2}$")

  fun membership(payload: String): String = format(MEMBERSHIP_PREFIX, payload)

  fun tenant(payload: String): String = format(TENANT_PREFIX, payload)

  fun format(prefix: Char, payload: String): String {
    val length = payloadLength(prefix)
    require(payload.length == length && payload.all { it in ALPHABET }) {
      "payload must be $length Crockford symbols"
    }
    return when (prefix) {
      MEMBERSHIP_PREFIX ->
        "$prefix${payload.substring(0, 3)}-${payload.substring(3, 7)}-${payload.substring(7, length)}"
      TENANT_PREFIX ->
        "$prefix${payload.substring(0, 2)}-${payload.substring(2, 3)}-${payload.substring(3, length)}"
      else -> error("prefix must be M or T")
    }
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
