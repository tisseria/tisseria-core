package com.tisseria.iam.domain.model

/**
 * Public codes stored as membershipId (M…) and tenantId (T…).
 * Alphabet is Crockford base32 without I, L, O and U, so codes stay readable.
 */
object PublicRecordCode {
  const val ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"
  const val PAYLOAD_LENGTH = 10
  const val MEMBERSHIP_PREFIX = 'M'
  const val TENANT_PREFIX = 'T'
  private val SYMBOL = "[0-9A-HJKMNP-TV-Z]"
  val MEMBERSHIP = Regex("^$MEMBERSHIP_PREFIX$SYMBOL{3}-$SYMBOL{4}-$SYMBOL{3}$")
  val TENANT = Regex("^$TENANT_PREFIX$SYMBOL{3}-$SYMBOL{4}-$SYMBOL{3}$")

  fun membership(payload: String): String = format(MEMBERSHIP_PREFIX, payload)

  fun tenant(payload: String): String = format(TENANT_PREFIX, payload)

  fun format(prefix: Char, payload: String): String {
    require(prefix == MEMBERSHIP_PREFIX || prefix == TENANT_PREFIX) { "prefix must be M or T" }
    require(payload.length == PAYLOAD_LENGTH && payload.all { it in ALPHABET }) { "payload must be $PAYLOAD_LENGTH Crockford symbols" }
    return "$prefix${payload.substring(0, 3)}-${payload.substring(3, 7)}-${payload.substring(7, PAYLOAD_LENGTH)}"
  }

  fun fromIndex(prefix: Char, index: Int): String {
    require(index >= 0) { "index must not be negative" }
    val base = ALPHABET.length
    var value = index
    val chars = CharArray(PAYLOAD_LENGTH)
    for (position in PAYLOAD_LENGTH - 1 downTo 0) {
      chars[position] = ALPHABET[value % base]
      value /= base
    }
    return format(prefix, String(chars))
  }

  fun isMembership(value: String): Boolean = MEMBERSHIP.matches(value)

  fun isTenant(value: String): Boolean = TENANT.matches(value)
}
