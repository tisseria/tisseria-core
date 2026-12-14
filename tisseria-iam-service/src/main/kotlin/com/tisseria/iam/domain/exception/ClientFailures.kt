package com.tisseria.iam.domain.exception

/** Public HTTP messages. Internal IamException text stays in logs. */
object ClientFailures {
  const val NOT_AUTHORIZED = "This operation is not authorized"

  fun message(code: IamErrorCode, internal: String): String =
    when (code) {
      IamErrorCode.ACCESS_DENIED,
      IamErrorCode.INSUFFICIENT_SCOPE,
      -> NOT_AUTHORIZED
      else -> internal
    }
}
