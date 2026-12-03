package com.tisseria.iam.application.workflow

import com.tisseria.iam.domain.api.UserProvisioningApi
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.AuthenticationPolicy
import com.tisseria.iam.domain.model.HumanLoginClientConfig
import com.tisseria.iam.domain.spi.HumanLoginClientRegistrySpi
import com.tisseria.iam.domain.spi.IdentityProviderPort
import com.tisseria.iam.domain.validator.AuthenticationRequestValidator
import org.slf4j.LoggerFactory

class UserProvisioningService(
  private val loginClientRegistry: HumanLoginClientRegistrySpi,
  private val identities: IdentityProviderPort,
  private val policy: AuthenticationPolicy,
) : UserProvisioningApi {
  override fun provision(username: String, password: String, productCode: String, email: String) {
    AuthenticationRequestValidator.requireCredentials(username, password)
    if (email.isBlank()) {
      throw IamException(IamErrorCode.IDENTITY_PROVIDER_ERROR, "Identity provider request failed")
    }
    val normalizedProduct = productCode.trim()
    val normalizedUser = username.trim()
    val client = clientFor(normalizedProduct)
    val temporary = policy.forcePasswordChangeOnCreation
    if (temporary) {
      identities.provisionTemporaryUser(client, normalizedUser, password, email.trim())
    } else {
      identities.provisionPermanentUser(client, normalizedUser, password, email.trim())
    }
    log.info("auth.user.provisioned product={} username={} temporary={}", normalizedProduct, normalizedUser, temporary)
  }

  private fun clientFor(productCode: String): HumanLoginClientConfig =
    loginClientRegistry.loginClientForProduct(productCode)
      ?: throw IamException(IamErrorCode.UNKNOWN_PRODUCT, "Unknown or unconfigured product: $productCode")

  companion object {
    private val log = LoggerFactory.getLogger(UserProvisioningService::class.java)
  }
}
