package com.tisseria.gateway.infra.account

object UnexpectedClientError {
  const val REF = "ERR-001"
  const val BODY =
    """{"code":"UNEXPECTED_ERROR","message":"An unexpected error occurred","errorRef":"$REF"}"""

  fun outcome(status: Int, body: String): AccountOutcome {
    if (status < 500 || structuredIamError(body)) {
      return AccountOutcome(status, body)
    }
    return AccountOutcome(status, BODY)
  }

  private fun structuredIamError(body: String): Boolean {
    val text = body.trim()
    if (text.contains("\"timestamp\"") || text.contains("Internal Server Error")) {
      return false
    }
    return text.contains("\"code\"")
  }
}
