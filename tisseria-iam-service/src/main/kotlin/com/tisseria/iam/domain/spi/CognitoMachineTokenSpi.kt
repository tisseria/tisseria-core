package com.tisseria.iam.domain.spi

import com.tisseria.iam.domain.model.HumanLoginTokens

interface CognitoMachineTokenSpi {
  fun fetchClientCredentialsToken(
    tokenUri: String,
    clientId: String,
    clientSecret: String,
    scope: String,
  ): HumanLoginTokens
}