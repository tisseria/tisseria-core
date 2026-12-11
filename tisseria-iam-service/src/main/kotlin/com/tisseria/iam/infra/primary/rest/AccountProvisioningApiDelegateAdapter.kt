package com.tisseria.iam.infra.primary.rest

import com.tisseria.iam.domain.api.AccountProvisioningApi
import com.tisseria.iam.generated.api.AccountProvisioningApiDelegate
import com.tisseria.iam.generated.model.ProvisionAccountRequest
import com.tisseria.iam.generated.model.ProvisionedAccountResponse
import com.tisseria.iam.infra.converter.ProvisionedAccountOpenApiConverter
import com.tisseria.iam.infra.security.toUserTokenClaims
import org.springframework.http.ResponseEntity
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.stereotype.Service

@Service
class AccountProvisioningApiDelegateAdapter(
  private val accountProvisioningApi: AccountProvisioningApi,
  private val openApiConverter: ProvisionedAccountOpenApiConverter,
) : AccountProvisioningApiDelegate {

  override fun provisionAccount(provisionAccountRequest: ProvisionAccountRequest): ResponseEntity<ProvisionedAccountResponse> {
    val account =
      accountProvisioningApi.open(
        caller = currentJwt().token.toUserTokenClaims(),
        username = provisionAccountRequest.username,
        email = provisionAccountRequest.email,
        password = provisionAccountRequest.password,
        consumerReference = provisionAccountRequest.consumerReference,
        membershipUsername = provisionAccountRequest.membershipUsername,
        firstName = provisionAccountRequest.firstName,
        lastName = provisionAccountRequest.lastName,
        phoneNumber = provisionAccountRequest.phoneNumber,
      )
    return ResponseEntity.ok(openApiConverter.convert(account))
  }

  private fun currentJwt(): JwtAuthenticationToken {
    val authentication = SecurityContextHolder.getContext().authentication
    check(authentication is JwtAuthenticationToken) { "Expected JWT authentication" }
    return authentication
  }
}
