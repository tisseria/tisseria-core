package com.tisseria.iam.infra.secondary.id

import com.tisseria.iam.domain.model.PublicRecordCode
import java.security.SecureRandom

class SecureRandomPublicCodeGenerator(
  private val random: SecureRandom = SecureRandom(),
) {
  fun nextMembershipId(): String = next(PublicRecordCode.MEMBERSHIP_PREFIX, PublicRecordCode.MEMBERSHIP_PAYLOAD_LENGTH)

  fun nextTenantId(): String = next(PublicRecordCode.TENANT_PREFIX, PublicRecordCode.TENANT_PAYLOAD_LENGTH)

  private fun next(prefix: Char, length: Int): String {
    val payload =
      buildString(length) {
        repeat(length) {
          append(PublicRecordCode.ALPHABET[random.nextInt(PublicRecordCode.ALPHABET.length)])
        }
      }
    return PublicRecordCode.format(prefix, payload)
  }
}
