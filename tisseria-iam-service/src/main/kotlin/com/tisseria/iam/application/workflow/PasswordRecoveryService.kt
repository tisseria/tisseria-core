package com.tisseria.iam.application.workflow

import com.tisseria.iam.domain.api.PasswordRecoveryApi
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.HumanLoginClientConfig
import com.tisseria.iam.domain.spi.HumanLoginClientRegistrySpi
import com.tisseria.iam.domain.spi.IdentityProviderPort
import com.tisseria.iam.domain.spi.model.PasswordResetDispatch
import com.tisseria.iam.domain.validator.AuthenticationRequestValidator
import java.time.Clock
import org.slf4j.LoggerFactory

class PasswordRecoveryService(
  private val loginClientRegistry: HumanLoginClientRegistrySpi,
  private val identities: IdentityProviderPort,
  private val accessGuard: AccountAccessGuard,
  private val clock: Clock,
) : PasswordRecoveryApi {
  override fun requestReset(username: String, productCode: String) {
    val normalizedProduct = productCode.trim()
    if (username.isBlank()) {
      log.warn("auth.password_reset.ignored product={} reason=blank_username", normalizedProduct)
      return
    }
    val client = clientFor(normalizedProduct)
    when (identities.requestPasswordReset(client, username.trim())) {
      PasswordResetDispatch.ACCEPTED, PasswordResetDispatch.UNKNOWN_ACCOUNT ->
        log.info("auth.password_reset.requested product={}", normalizedProduct)
    }
  }

  override fun confirmReset(username: String, productCode: String, code: String, newPassword: String) {
    AuthenticationRequestValidator.requireVerificationCode(code)
    AuthenticationRequestValidator.requireNewPassword(newPassword)
    if (username.isBlank()) {
      throw IamException(IamErrorCode.INVALID_CODE, "Invalid code")
    }
    val normalizedUser = username.trim()
    val client = clientFor(productCode.trim())
    identities.confirmPasswordReset(client, normalizedUser, code.trim(), newPassword)
    accessGuard.markPasswordChanged(normalizedUser, clock.instant())
    log.info("auth.password_reset.confirmed product={} username={}", productCode.trim(), normalizedUser)
  }

  private fun clientFor(productCode: String): HumanLoginClientConfig =
    loginClientRegistry.loginClientForProduct(productCode)
      ?: throw IamException(IamErrorCode.UNKNOWN_PRODUCT, "Unknown or unconfigured product: $productCode")

  companion object {
    private val log = LoggerFactory.getLogger(PasswordRecoveryService::class.java)
  }
}
