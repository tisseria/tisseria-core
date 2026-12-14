package com.tisseria.gateway.infra.iam

data class InternalClientRegistryResponse(
  val clients: List<RegisteredClientDto> = emptyList(),
)

data class RegisteredClientDto(
  val clientId: String = "",
  val productId: String = "",
  val callerType: String = "",
)

data class ResolvedInternalIdentityResponse(
  val productId: String = "",
  val subject: String = "",
  val membershipId: String = "",
  val tenantId: String? = null,
)

data class OAuthTokenResponse(
  val access_token: String = "",
  val expires_in: Long = 0,
  val token_type: String = "",
)

data class GatewayRevocationResponse(
  val revoked: Boolean = false,
)