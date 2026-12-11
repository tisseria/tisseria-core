package com.tisseria.iam.domain.api

import com.tisseria.iam.domain.model.ProductIdentityMapping
import com.tisseria.iam.domain.model.RegisteredClient
import com.tisseria.iam.domain.model.UserTokenClaims

interface GatewayInternalApi {
  fun listRegisteredClients(callerClaims: UserTokenClaims): List<RegisteredClient>

  fun resolveIdentity(
    callerClaims: UserTokenClaims,
    productId: String,
    subject: String,
  ): ProductIdentityMapping

  fun authorizeMachineCaller(callerClaims: UserTokenClaims)
}
