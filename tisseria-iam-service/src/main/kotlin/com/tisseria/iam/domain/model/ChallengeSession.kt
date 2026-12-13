package com.tisseria.iam.domain.model

import java.time.Instant

enum class ChallengePhase {
  PROVIDER,
  MFA_SETUP_VERIFY,
  LOCAL_PASSWORD_CHANGE,
  LOCAL_EMAIL_VERIFICATION,
}

data class ChallengeSession(
  val id: String,
  val type: ChallengeType,
  val providerSession: String,
  val providerChallengeName: String,
  val productCode: String,
  val username: String,
  val binding: String,
  val expiresAt: Instant,
  val attempts: Int,
  val phase: ChallengePhase,
  val reason: String?,
  val parameters: ChallengeParameters,
  val pendingAccessToken: String? = null,
  val pendingRefreshToken: String? = null,
  val pendingExpiresInSeconds: Int? = null,
)
