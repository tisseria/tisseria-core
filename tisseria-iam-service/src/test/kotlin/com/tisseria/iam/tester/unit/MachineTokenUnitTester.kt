package com.tisseria.iam.tester.unit

import com.tisseria.iam.application.workflow.MachineTokenService
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.HumanLoginTokens
import com.tisseria.iam.domain.model.MachineLoginClientConfig
import com.tisseria.iam.domain.spi.CognitoMachineTokenSpi
import com.tisseria.iam.domain.spi.MachineLoginClientRegistrySpi
import com.tisseria.iam.tester.MachineTokenTester
import com.tisseria.iam.testutil.fluent.MachineTokenTesterResult

class MachineTokenUnitTester : MachineTokenTester {

  private val cognito = RecordingCognitoMachineTokenSpi()

  private val loginRegistry =
    object : MachineLoginClientRegistrySpi {
      override fun loginClientForProduct(productCode: String): MachineLoginClientConfig? =
        when (productCode) {
          "tisseria" ->
            MachineLoginClientConfig(
              clientId = "2hppfq6s3otnsknahm74e0uric",
              clientSecret = "secret",
              scope = "tisseria-iam/authentication",
            )
          else -> null
        }
    }

  private val api =
    MachineTokenService(
      loginClientRegistry = loginRegistry,
      cognitoMachineToken = cognito,
      oauthTokenUri = "https://test.invalid/oauth2/token",
    )

  override fun clear() = cognito.reset()

  override fun issueToken(productCode: String): MachineTokenTesterResult {
    val tokens = api.issueToken(productCode)
    return MachineTokenTesterResult(tokens)
  }

  override fun assertUnknownProduct(productCode: String) {
    try {
      api.issueToken(productCode)
      error("Expected UNKNOWN_PRODUCT")
    } catch (ex: IamException) {
      require(ex.code == IamErrorCode.UNKNOWN_PRODUCT)
    }
  }

  private class RecordingCognitoMachineTokenSpi : CognitoMachineTokenSpi {
    fun reset() = Unit

    override fun fetchClientCredentialsToken(
      tokenUri: String,
      clientId: String,
      clientSecret: String,
      scope: String,
    ): HumanLoginTokens =
      HumanLoginTokens(
        accessToken = "machine-access-token",
        tokenType = "Bearer",
        expiresInSeconds = 3600,
      )
  }
}