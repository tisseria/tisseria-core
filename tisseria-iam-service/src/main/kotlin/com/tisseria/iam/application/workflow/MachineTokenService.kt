package com.tisseria.iam.application.workflow

import com.tisseria.iam.domain.api.MachineTokenApi
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.HumanLoginTokens
import com.tisseria.iam.domain.spi.CognitoMachineTokenSpi
import com.tisseria.iam.domain.spi.MachineLoginClientRegistrySpi
import org.slf4j.LoggerFactory

class MachineTokenService(
  private val loginClientRegistry: MachineLoginClientRegistrySpi,
  private val cognitoMachineToken: CognitoMachineTokenSpi,
  private val oauthTokenUri: String,
) : MachineTokenApi {

  override fun issueToken(productCode: String): HumanLoginTokens {
    val client =
      loginClientRegistry.loginClientForProduct(productCode.trim())
        ?: throw IamException(IamErrorCode.UNKNOWN_PRODUCT, "Unknown or unconfigured machine product: $productCode")
    val tokenUri = oauthTokenUri.trim()
    if (tokenUri.isEmpty()) {
      throw IamException(IamErrorCode.UNKNOWN_PRODUCT, "Cognito oauth token URI is not configured")
    }
    val tokens =
      cognitoMachineToken.fetchClientCredentialsToken(
        tokenUri = tokenUri,
        clientId = client.clientId,
        clientSecret = client.clientSecret,
        scope = client.scope,
      )
    log.info("auth.m2m.issued product={} clientId={}", productCode.trim(), client.clientId)
    return tokens
  }

  companion object {
    private val log = LoggerFactory.getLogger(MachineTokenService::class.java)
  }
}