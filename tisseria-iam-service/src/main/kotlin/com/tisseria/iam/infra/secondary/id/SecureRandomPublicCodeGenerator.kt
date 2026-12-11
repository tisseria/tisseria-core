package com.tisseria.iam.infra.secondary.id

import com.tisseria.iam.domain.model.PublicRecordCode
import java.security.SecureRandom

class SecureRandomPublicCodeGenerator(
  private val random: SecureRandom = SecureRandom(),
) {
  fun nextMembershipId(): String = next(PublicRecordCode.MEMBERSHIP_PREFIX)

  fun nextTenantId(): String = next(PublicRecordCode.TENANT_PREFIX)

  private fun next(prefix: Char): String {
    val payload =
      buildString(PublicRecordCode.PAYLOAD_LENGTH) {
        repeat(PublicRecordCode.PAYLOAD_LENGTH) {
          append(PublicRecordCode.ALPHABET[random.nextInt(PublicRecordCode.ALPHABET.length)])
        }
      }
    return PublicRecordCode.format(prefix, payload)
  }
}
