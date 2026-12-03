package com.tisseria.iam.domain.model

sealed interface ChallengeResponse {
  data class PasswordChange(val newPassword: String) : ChallengeResponse

  data class VerificationCode(val code: String) : ChallengeResponse

  data class MfaSelection(val method: String) : ChallengeResponse
}
