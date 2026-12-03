package com.tisseria.iam.application.workflow

import com.tisseria.iam.domain.api.MachineAuthenticationContextApi
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.AuthenticatedMachine
import com.tisseria.iam.domain.model.UserTokenClaims
import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MachineClientProductRegistrySpi

class MachineAuthenticationContextService(
  private val machineClientRegistry: MachineClientProductRegistrySpi,
  private val humanClientRegistry: HumanClientProductRegistrySpi,
) : MachineAuthenticationContextApi {

  override fun resolveFromTokenClaims(claims: UserTokenClaims): AuthenticatedMachine {
    if (claims.tokenUse != "access") {
      throw IamException(IamErrorCode.INVALID_TOKEN_USE, "JWT token_use must be access")
    }
    val clientId = claims.clientId?.trim().orEmpty()
    if (clientId.isEmpty()) {
      throw IamException(IamErrorCode.UNKNOWN_CLIENT, "JWT client_id is required")
    }
    if (humanClientRegistry.productCodeForHumanClient(clientId) != null) {
      throw IamException(
        IamErrorCode.INVALID_CLIENT_TYPE,
        "Human tokens cannot access machine context",
      )
    }
    val productCode =
      machineClientRegistry.productCodeForMachineClient(clientId)
        ?: throw IamException(IamErrorCode.UNKNOWN_CLIENT, "Unknown machine client_id: $clientId")
    return AuthenticatedMachine(
      authenticated = true,
      clientId = clientId,
      productCode = productCode,
      scopes = claims.scopes,
    )
  }
}