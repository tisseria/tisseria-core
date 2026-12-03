package com.tisseria.iam.domain.api

data class TotpEnrollment(val secretCode: String)

interface MfaEnrollmentApi {
  fun beginTotp(accessToken: String): TotpEnrollment

  fun confirmTotp(accessToken: String, code: String)
}
