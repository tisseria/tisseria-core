package com.tisseria.iam.infra.primary.rest

import com.tisseria.iam.domain.api.MachineAuthenticationContextApi
import com.tisseria.iam.domain.api.MachineTokenApi
import com.tisseria.iam.generated.api.MachineAuthenticationApiDelegate
import com.tisseria.iam.generated.model.AuthenticatedMachineResponse
import com.tisseria.iam.generated.model.M2mTokenRequest
import com.tisseria.iam.generated.model.M2mTokenResponse
import com.tisseria.iam.infra.converter.AuthenticatedMachineOpenApiConverter
import com.tisseria.iam.infra.converter.HumanLoginOpenApiConverter
import com.tisseria.iam.infra.security.toUserTokenClaims
import org.springframework.http.ResponseEntity
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.stereotype.Service

@Service
class MachineAuthApiDelegateAdapter(
  private val machineTokenApi: MachineTokenApi,
  private val machineAuthenticationContextApi: MachineAuthenticationContextApi,
  private val humanLoginOpenApiConverter: HumanLoginOpenApiConverter,
  private val machineOpenApiConverter: AuthenticatedMachineOpenApiConverter,
) : MachineAuthenticationApiDelegate {

  override fun postAuthM2mToken(m2mTokenRequest: M2mTokenRequest): ResponseEntity<M2mTokenResponse> {
    val tokens = machineTokenApi.issueToken(m2mTokenRequest.productCode)
    return ResponseEntity.ok(humanLoginOpenApiConverter.convertM2mToken(tokens))
  }

  override fun getAuthM2mContext(): ResponseEntity<AuthenticatedMachineResponse> {
    val authentication = SecurityContextHolder.getContext().authentication
    require(authentication is JwtAuthenticationToken) {
      "Expected JWT authentication"
    }
    val machine =
      machineAuthenticationContextApi.resolveFromTokenClaims(authentication.token.toUserTokenClaims())
    return ResponseEntity.ok(machineOpenApiConverter.convert(machine))
  }
}