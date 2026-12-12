package com.tisseria.gateway.infra.jwt

import com.tisseria.gateway.config.GatewayProperties
import com.tisseria.gateway.infra.host.TrustedHostProductResolver
import com.tisseria.gateway.infra.iam.IamInternalClient
import com.tisseria.gateway.infra.registry.CachedIdentityResolver
import com.tisseria.gateway.infra.registry.CallerType
import com.tisseria.gateway.infra.registry.ClientRegistryHolder
import com.tisseria.iam.lib.jwt.InternalAccessTokenMintRequest
import com.tisseria.iam.lib.jwt.TisseriaInternalJwtEncoder
import com.tisseria.iam.lib.jwt.TisseriaJwtClaimNames
import org.springframework.beans.factory.ObjectProvider
import org.springframework.http.HttpHeaders
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.stereotype.Service

@Service
class InternalAccessTokenExchangeService(
  private val cognitoAccessTokenDecoder: JwtDecoder,
  private val internalJwtEncoderProvider: ObjectProvider<TisseriaInternalJwtEncoder>,
  private val clientRegistryHolder: ClientRegistryHolder,
  private val hostProductResolver: TrustedHostProductResolver,
  private val iamInternalClient: IamInternalClient,
  private val identityResolver: CachedIdentityResolver,
  private val properties: GatewayProperties,
) {

  fun exchange(
    authorizationHeader: String?,
    hostHeader: String?,
    tenantHeader: String? = null,
    requestPath: String? = null,
  ): ExchangeOutcome {
    val internalJwtEncoder =
      internalJwtEncoderProvider.ifAvailable
        ?: return ExchangeOutcome.failure(503, "Internal JWT minting is not configured")
    val bearer = bearerToken(authorizationHeader)
      ?: return ExchangeOutcome.failure(401, "Bearer token required")
    val cognitoJwt =
      try {
        cognitoAccessTokenDecoder.decode(bearer)
      } catch (_: Exception) {
        return ExchangeOutcome.failure(401, "Invalid access token")
      }
    val hostProduct =
      hostProductResolver.resolve(hostHeader)
        ?: return ExchangeOutcome.failure(404, "Unknown host for product routing")
    val clientId = cognitoClientId(cognitoJwt)
    val registry = clientRegistryHolder.currentSnapshot()
    if (registry.refreshedAt == null) {
      return ExchangeOutcome.failure(503, "IAM client registry unavailable")
    }
    val registered = registry.byClientId[clientId]
    if (registered == null || registered.productId != hostProduct) {
      return ExchangeOutcome.failure(403, "Token does not match host product")
    }
    if (requestPath.orEmpty().startsWith("/api/") && registered.callerType == CallerType.M2M) {
      return ExchangeOutcome.failure(403, "Machine tokens cannot access product APIs")
    }
    val subject = cognitoJwt.subject?.trim().orEmpty()
    if (subject.isEmpty()) {
      return ExchangeOutcome.failure(401, "Invalid access token subject")
    }
    if (properties.revocation.enabled) {
      try {
        if (iamInternalClient.isRevoked(subject, cognitoJwt.issuedAt)) {
          return ExchangeOutcome.failure(401, "Access revoked")
        }
      } catch (_: Exception) {
        if (properties.revocation.failClosed) {
          return ExchangeOutcome.failure(503, "Revocation service unavailable")
        }
      }
    }
    val membershipId =
      identityResolver.resolve(registered.productId, subject)?.userId?.trim()?.takeIf { it.isNotEmpty() }
    val tenantId = tenantHeader?.trim()?.takeIf { it.isNotEmpty() }
    val internal =
      internalJwtEncoder.mint(
        InternalAccessTokenMintRequest(
          subject = subject,
          productId = registered.productId,
          clientId = clientId,
          callerType = registered.callerType.name,
          userId = membershipId,
          tenantId = tenantId,
        ),
      )
    return ExchangeOutcome.success(
      MintedInternalAccessToken(
        accessToken = internal,
        productId = registered.productId,
        clientId = clientId,
        callerType = registered.callerType.name,
        subject = subject,
        membershipId = membershipId,
      ),
    )
  }

  private fun cognitoClientId(jwt: Jwt): String =
    jwt.getClaimAsString("client_id")?.trim()
      ?: jwt.getClaimAsString(TisseriaJwtClaimNames.CLIENT_ID)?.trim()
      ?: jwt.getClaimAsString("azp")?.trim()
      ?: ""

  private fun bearerToken(header: String?): String? {
    if (header.isNullOrBlank() || !header.startsWith("Bearer ", ignoreCase = true)) {
      return null
    }
    return header.substring(7).trim().takeIf { it.isNotEmpty() }
  }
}

data class MintedInternalAccessToken(
  val accessToken: String,
  val productId: String,
  val clientId: String,
  val callerType: String,
  val subject: String,
  val membershipId: String? = null,
)

sealed class ExchangeOutcome {
  data class Success(val token: MintedInternalAccessToken) : ExchangeOutcome()

  data class Failure(val status: Int, val message: String) : ExchangeOutcome()

  companion object {
    fun success(token: MintedInternalAccessToken): ExchangeOutcome = Success(token)

    fun failure(status: Int, message: String): ExchangeOutcome = Failure(status, message)
  }
}