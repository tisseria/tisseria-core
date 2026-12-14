package com.tisseria.gateway.infra.jwt

import com.tisseria.gateway.config.GatewayProperties
import com.tisseria.gateway.infra.access.SeatContext
import com.tisseria.gateway.infra.access.SeatContextLoader
import com.tisseria.gateway.infra.host.TrustedHostProductResolver
import com.tisseria.gateway.infra.iam.HostSeatProbe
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
  private val hostSeatProbe: HostSeatProbe,
  private val seatContexts: SeatContextLoader,
  private val identityResolver: CachedIdentityResolver,
  private val properties: GatewayProperties,
) {

  fun exchange(
    authorizationHeader: String?,
    hostHeader: String?,
    tenantHeader: String? = null,
    requestPath: String? = null,
    productHeader: String? = null,
  ): ExchangeOutcome {
    val internalJwtEncoder =
      internalJwtEncoderProvider.ifAvailable
        ?: return ExchangeOutcome.failure(503, "Internal JWT minting is not configured")
    val bearer = bearerToken(authorizationHeader)
      ?: return ExchangeOutcome.failure(401, "Bearer token required")
    val hostProduct =
      hostProductResolver.resolve(hostHeader)
        ?: return ExchangeOutcome.failure(404, "Unknown host for product routing")
    if (requestPath.orEmpty().startsWith("/tenants/")) {
      internalJwtEncoder.decode(bearer)?.let { internal ->
        return forwardInternal(internal, bearer, hostProduct)
      }
    }
    val cognitoJwt =
      try {
        cognitoAccessTokenDecoder.decode(bearer)
      } catch (_: Exception) {
        return ExchangeOutcome.failure(401, "Invalid access token")
      }
    val clientId = cognitoClientId(cognitoJwt)
    val registry = clientRegistryHolder.currentSnapshot()
    if (registry.refreshedAt == null) {
      return ExchangeOutcome.failure(503, "IAM client registry unavailable")
    }
    val registered = registry.byClientId[clientId]
      ?: return ExchangeOutcome.failure(403, "Token does not match host product")
    val path = requestPath.orEmpty()
    if (path.startsWith("/api/") && registered.callerType == CallerType.M2M) {
      return ExchangeOutcome.failure(403, "Machine tokens cannot access product APIs")
    }
    val requested =
      productHeader?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: hostProduct
    val subject = cognitoJwt.subject?.trim().orEmpty()
    if (subject.isEmpty()) {
      return ExchangeOutcome.failure(401, "Invalid access token subject")
    }
    val apiCall = path.startsWith("/api/")
    val namedTenant =
      if (apiCall) {
        val fromHeader = tenantHeader?.trim()?.takeIf { it.isNotEmpty() }
        val fromPath = apiTenantId(path)
        if (fromHeader != null && fromPath != null && fromHeader != fromPath) {
          return ExchangeOutcome.failure(403, "Tenant header does not match path")
        }
        fromHeader ?: fromPath
      } else {
        apiTenantId(path)
      }
    val tenantScoped = apiCall || path.startsWith("/tenants/")
    val actingProduct =
      if (registered.productId == requested && requested == hostProduct) {
        requested
      } else if (
        registered.callerType == CallerType.H2M &&
        tenantScoped &&
        hostSeat(bearer, requested, namedTenant ?: singleSeatTenant(apiCall, requested, subject))
      ) {
        requested
      } else {
        return ExchangeOutcome.failure(403, "Token does not match host product")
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
    var seat: SeatContext? = null
    if (apiCall && registered.callerType == CallerType.H2M) {
      val tenant = namedTenant ?: singleSeatTenant(true, actingProduct, subject)
      if (tenant != null) {
        seat = seatContexts.seat(bearer, actingProduct, subject, tenant)
        if (seat == null && namedTenant != null) {
          return ExchangeOutcome.failure(403, "No active seat on this tenant")
        }
      }
    }
    val membershipId =
      seat?.membershipId
        ?: if (actingProduct == registered.productId) {
          identityResolver.resolve(registered.productId, subject)?.userId?.trim()?.takeIf { it.isNotEmpty() }
        } else {
          null
        }
    val tenantId = seat?.tenantId
    val internal =
      internalJwtEncoder.mint(
        InternalAccessTokenMintRequest(
          subject = subject,
          productId = actingProduct,
          clientId = clientId,
          callerType = registered.callerType.name,
          userId = membershipId,
          tenantId = tenantId,
        ),
      )
    return ExchangeOutcome.success(
      MintedInternalAccessToken(
        accessToken = internal,
        productId = actingProduct,
        clientId = clientId,
        callerType = registered.callerType.name,
        subject = subject,
        membershipId = membershipId,
        tenantId = tenantId,
        accessContext = seat?.json,
      ),
    )
  }

  private fun singleSeatTenant(apiCall: Boolean, productId: String, subject: String): String? =
    if (apiCall) identityResolver.resolve(productId, subject)?.tenantId?.trim()?.takeIf { it.isNotEmpty() } else null

  private fun forwardInternal(jwt: Jwt, bearer: String, hostProduct: String): ExchangeOutcome {
    val product = jwt.getClaimAsString(TisseriaJwtClaimNames.PRODUCT_ID)?.trim()?.lowercase().orEmpty()
    if (product.isEmpty() || product != hostProduct) {
      return ExchangeOutcome.failure(403, "Token does not match host product")
    }
    val caller = jwt.getClaimAsString(TisseriaJwtClaimNames.CALLER_TYPE)?.trim()?.uppercase().orEmpty()
    if (caller != CallerType.H2M.name) {
      return ExchangeOutcome.failure(403, "Machine tokens cannot access tenant administration")
    }
    val subject = jwt.subject?.trim().orEmpty()
    if (subject.isEmpty()) {
      return ExchangeOutcome.failure(401, "Invalid access token subject")
    }
    if (properties.revocation.enabled) {
      try {
        if (iamInternalClient.isRevoked(subject, jwt.issuedAt)) {
          return ExchangeOutcome.failure(401, "Access revoked")
        }
      } catch (_: Exception) {
        if (properties.revocation.failClosed) {
          return ExchangeOutcome.failure(503, "Revocation service unavailable")
        }
      }
    }
    return ExchangeOutcome.success(
      MintedInternalAccessToken(
        accessToken = bearer,
        productId = product,
        clientId = jwt.getClaimAsString(TisseriaJwtClaimNames.CLIENT_ID)?.trim().orEmpty(),
        callerType = caller,
        subject = subject,
        membershipId = jwt.getClaimAsString(TisseriaJwtClaimNames.USER_ID)?.trim()?.takeIf { it.isNotEmpty() },
      ),
    )
  }

  private fun hostSeat(bearer: String, productId: String, tenant: String?): Boolean =
    tenant != null && hostSeatProbe.hasActiveSeat(bearer, productId, tenant)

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

private val API_TENANT = Regex("^/api/v1/tenants/([^/]+)(?:/|$)")
private val PUBLIC_TENANT = Regex("^/tenants/([^/]+)(?:/|$)")

internal fun apiTenantId(path: String?): String? {
  val raw = path.orEmpty()
  val match = API_TENANT.find(raw) ?: PUBLIC_TENANT.find(raw) ?: return null
  return match.groupValues[1].trim().takeIf { it.isNotEmpty() }
}

data class MintedInternalAccessToken(
  val accessToken: String,
  val productId: String,
  val clientId: String,
  val callerType: String,
  val subject: String,
  val membershipId: String? = null,
  val tenantId: String? = null,
  val accessContext: String? = null,
)

sealed class ExchangeOutcome {
  data class Success(val token: MintedInternalAccessToken) : ExchangeOutcome()

  data class Failure(val status: Int, val message: String) : ExchangeOutcome()

  companion object {
    fun success(token: MintedInternalAccessToken): ExchangeOutcome = Success(token)

    fun failure(status: Int, message: String): ExchangeOutcome = Failure(status, message)
  }
}