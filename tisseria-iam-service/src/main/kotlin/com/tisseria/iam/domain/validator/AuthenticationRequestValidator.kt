package com.tisseria.iam.domain.validator

import com.tisseria.iam.domain.exception.AuthenticationFailures
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.ChallengeResponse

object AuthenticationRequestValidator {
  fun requireCredentials(username: String, password: String) {
    if (username.isBlank() || password.isBlank()) {
      throw AuthenticationFailures.exception(IamErrorCode.INVALID_CREDENTIALS)
    }
  }

  fun requireVerificationCode(code: String) {
    if (code.isBlank()) {
      throw AuthenticationFailures.exception(IamErrorCode.INVALID_CODE)
    }
  }

  fun requireNewPassword(password: String) {
    if (password.isBlank()) {
      throw IamException(IamErrorCode.INVALID_CHALLENGE_RESPONSE, "A new password is required")
    }
  }

  fun parseChallengeResponse(
    newPassword: String?,
    code: String?,
    method: String?,
  ): ChallengeResponse {
    val provided =
      listOfNotNull(
        newPassword?.let { ChallengeResponse.PasswordChange(it) },
        code?.let { ChallengeResponse.VerificationCode(it) },
        method?.let { ChallengeResponse.MfaSelection(it) },
      )
    if (provided.size != 1) {
      throw AuthenticationFailures.exception(IamErrorCode.INVALID_CHALLENGE_RESPONSE)
    }
    return provided.single()
  }
}
