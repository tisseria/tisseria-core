package com.tisseria.iam.infra.converter

import com.tisseria.iam.domain.model.AuthenticatedMachine
import com.tisseria.iam.generated.model.AuthenticatedMachineResponse
import org.springframework.stereotype.Component

@Component
class AuthenticatedMachineOpenApiConverter {

  fun convert(machine: AuthenticatedMachine): AuthenticatedMachineResponse =
    AuthenticatedMachineResponse(
      authenticated = machine.authenticated,
      clientId = machine.clientId,
      productCode = machine.productCode,
      scopes = machine.scopes,
    )
}