package com.tisseria.iam.infra.secondary.cognito

import com.tisseria.iam.domain.model.ChallengeType

object CognitoChallengeMapper {
  fun toType(providerChallengeName: String?): ChallengeType? =
    when (providerChallengeName) {
      "NEW_PASSWORD_REQUIRED" -> ChallengeType.PASSWORD_CHANGE_REQUIRED
      "SMS_OTP" -> ChallengeType.SMS_OTP_REQUIRED
      "EMAIL_OTP" -> ChallengeType.EMAIL_OTP_REQUIRED
      "SMS_MFA" -> ChallengeType.SMS_MFA_REQUIRED
      "SOFTWARE_TOKEN_MFA" -> ChallengeType.TOTP_MFA_REQUIRED
      "MFA_SETUP" -> ChallengeType.MFA_SETUP_REQUIRED
      "SELECT_MFA_TYPE" -> ChallengeType.MFA_SELECTION_REQUIRED
      null, "" -> null
      else -> null
    }

  fun responseParameter(providerChallengeName: String): String? =
    when (providerChallengeName) {
      "NEW_PASSWORD_REQUIRED" -> "NEW_PASSWORD"
      "SMS_OTP" -> "SMS_OTP_CODE"
      "EMAIL_OTP" -> "EMAIL_OTP_CODE"
      "SMS_MFA" -> "SMS_MFA_CODE"
      "SOFTWARE_TOKEN_MFA" -> "SOFTWARE_TOKEN_MFA_CODE"
      "SELECT_MFA_TYPE" -> "ANSWER"
      else -> null
    }
}
