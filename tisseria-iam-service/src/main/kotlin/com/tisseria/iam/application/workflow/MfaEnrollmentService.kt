package com.tisseria.iam.application.workflow

import com.tisseria.iam.domain.api.MfaEnrollmentApi
import com.tisseria.iam.domain.api.TotpEnrollment
import com.tisseria.iam.domain.exception.AuthenticationFailures
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.spi.IdentityProviderPort
import com.tisseria.iam.domain.validator.AuthenticationRequestValidator
import org.slf4j.LoggerFactory

class MfaEnrollmentService(
  private val identities: IdentityProviderPort,
) : MfaEnrollmentApi {
  override fun beginTotp(accessToken: String): TotpEnrollment {
    if (accessToken.isBlank()) {
      throw AuthenticationFailures.exception(IamErrorCode.INVALID_CREDENTIALS)
    }
    val association = identities.beginTotpEnrollment(accessToken)
    if (association.secretCode.isBlank()) {
      log.error("auth.mfa.enroll.failed reason=empty_secret")
      throw AuthenticationFailures.exception(IamErrorCode.IDENTITY_PROVIDER_ERROR)
    }
    log.info("auth.mfa.enroll.started")
    return TotpEnrollment(secretCode = association.secretCode)
  }

  override fun confirmTotp(accessToken: String, code: String) {
    if (accessToken.isBlank()) {
      throw AuthenticationFailures.exception(IamErrorCode.INVALID_CREDENTIALS)
    }
    AuthenticationRequestValidator.requireVerificationCode(code)
    identities.confirmTotpEnrollment(accessToken, code.trim())
    log.info("auth.mfa.enroll.confirmed")
  }

  companion object {
    private val log = LoggerFactory.getLogger(MfaEnrollmentService::class.java)
  }
}
