package com.tisseria.iam.infra.primary.rest

import com.tisseria.iam.domain.api.GatewayInternalApi
import com.tisseria.iam.generated.api.GatewayInternalApiDelegate
import com.tisseria.iam.generated.model.InternalClientRegistryResponse
import com.tisseria.iam.generated.model.ResolvedInternalIdentityResponse
import com.tisseria.iam.infra.converter.GatewayInternalOpenApiConverter
import com.tisseria.iam.infra.security.toUserTokenClaims
import org.springframework.http.ResponseEntity
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.stereotype.Service

@Service
class GatewayInternalApiDelegateAdapter(
  private val gatewayInternalApi: GatewayInternalApi,
  private val openApiConverter: GatewayInternalOpenApiConverter,
) : GatewayInternalApiDelegate {

  override fun getInternalClients(): ResponseEntity<InternalClientRegistryResponse> {
    val clients = gatewayInternalApi.listRegisteredClients(currentJwt().token.toUserTokenClaims())
    return ResponseEntity.ok(openApiConverter.toClientRegistry(clients))
  }

  override fun resolveInternalIdentity(
    productId: String,
    subject: String,
  ): ResponseEntity<ResolvedInternalIdentityResponse> {
    val resolved = gatewayInternalApi.resolveIdentity(currentJwt().token.toUserTokenClaims(), productId, subject)
    return ResponseEntity.ok(openApiConverter.toResolvedIdentity(resolved))
  }

  private fun currentJwt(): JwtAuthenticationToken {
    val authentication = SecurityContextHolder.getContext().authentication
    require(authentication is JwtAuthenticationToken) {
      "Expected JWT authentication"
    }
    return authentication
  }
}
