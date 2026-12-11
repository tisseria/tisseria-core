package com.tisseria.iam.infra.converter

import com.tisseria.iam.domain.model.AccessContextInvalidated

object AccessInvalidationJson {
  fun write(event: AccessContextInvalidated): String {
    val normalized = event.normalized()
    return buildString {
      append('{')
      field("eventType", AccessContextInvalidated.EVENT_TYPE)
      field("invalidationId", normalized.invalidationId)
      field("productId", normalized.productId)
      field("tenantId", normalized.tenantId)
      field("membershipId", normalized.membershipId)
      field("occurredAt", normalized.occurredAt.toString())
      field("reason", normalized.reason)
      append("\"contractVersion\":").append(normalized.contractVersion)
      append('}')
    }
  }

  private fun StringBuilder.field(name: String, value: String) {
    append('"').append(name).append("\":\"").append(escape(value)).append("\",")
  }

  private fun escape(value: String): String =
    buildString(value.length) {
      value.forEach { char ->
        when (char) {
          '\\' -> append("\\\\")
          '"' -> append("\\\"")
          '\n' -> append("\\n")
          '\r' -> append("\\r")
          '\t' -> append("\\t")
          else -> append(char)
        }
      }
    }
}
