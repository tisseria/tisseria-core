package com.tisseria.iam.domain.exception

object AuthenticationFailures {
  const val ACCESS_REVOKED_MESSAGE = "Access revoked"

  fun message(code: IamErrorCode): String =
    when (code) {
      IamErrorCode.INVALID_CREDENTIALS -> "Invalid username or password"
      IamErrorCode.INVALID_CODE -> "Invalid code"
      IamErrorCode.INVALID_CHALLENGE_RESPONSE -> "Invalid challenge response"
      IamErrorCode.CHALLENGE_INVALID_OR_EXPIRED -> "Challenge is invalid or expired"
      IamErrorCode.CHALLENGE_NOT_ENABLED -> "Challenge is not enabled"
      IamErrorCode.UNSUPPORTED_CHALLENGE -> "Unsupported challenge"
      IamErrorCode.TOO_MANY_REQUESTS -> "Too many attempts"
      IamErrorCode.IDENTITY_PROVIDER_ERROR -> "Identity provider request failed"
      IamErrorCode.ACCESS_REVOKED -> ACCESS_REVOKED_MESSAGE
      IamErrorCode.PASSWORD_RESET_REQUIRED -> "Password recovery is required"
      IamErrorCode.AUTH_FLOW_NOT_ENABLED ->
        "Cognito app client must enable ALLOW_ADMIN_USER_PASSWORD_AUTH or ALLOW_USER_PASSWORD_AUTH"
      IamErrorCode.UNKNOWN_PRODUCT -> "Unknown or unconfigured product"
      else -> code.name
    }

  fun exception(code: IamErrorCode): IamException = IamException(code, message(code))
}
