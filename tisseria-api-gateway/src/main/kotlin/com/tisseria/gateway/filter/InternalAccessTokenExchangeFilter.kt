package com.tisseria.gateway.filter

import com.tisseria.gateway.infra.host.TrustedHostProductResolver
import com.tisseria.gateway.config.GatewayProperties
import com.tisseria.gateway.infra.iam.IamInternalClient
import com.tisseria.gateway.infra.registry.ClientRegistryHolder
import com.tisseria.iam.lib.jwt.InternalAccessTokenMintRequest
import com.tisseria.iam.lib.jwt.TisseriaInternalJwtEncoder
import com.tisseria.iam.lib.jwt.TisseriaJwtClaimNames
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletRequestWrapper
import jakarta.servlet.http.HttpServletResponse
import org.springframework.beans.factory.ObjectProvider
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.http.HttpHeaders
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter

// Sur les routes /api (préfixe) : valide Cognito, mint JWT interne, remplace Authorization.
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 40)
class InternalAccessTokenExchangeFilter(
  private val cognitoAccessTokenDecoder: JwtDecoder,
  private val internalJwtEncoderProvider: ObjectProvider<TisseriaInternalJwtEncoder>,
  private val clientRegistryHolder: ClientRegistryHolder,
  private val hostProductResolver: TrustedHostProductResolver,
  private val iamInternalClient: IamInternalClient,
  private val properties: GatewayProperties,
) : OncePerRequestFilter() {

  override fun shouldNotFilter(request: HttpServletRequest): Boolean {
    val path = request.requestURI.orEmpty()
    return !path.startsWith("/api/")
  }

  override fun doFilterInternal(
    request: HttpServletRequest,
    response: HttpServletResponse,
    filterChain: FilterChain,
  ) {
    val internalJwtEncoder = internalJwtEncoderProvider.ifAvailable
    if (internalJwtEncoder == null) {
      response.sendError(
        HttpServletResponse.SC_SERVICE_UNAVAILABLE,
        "Internal JWT minting is not configured",
      )
      return
    }
    val bearer = bearerToken(request.getHeader(HttpHeaders.AUTHORIZATION))
    if (bearer == null) {
      response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Bearer token required")
      return
    }
    val cognitoJwt =
      try {
        cognitoAccessTokenDecoder.decode(bearer)
      } catch (_: Exception) {
        response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Invalid access token")
        return
      }
    val hostProduct = hostProductResolver.resolve(request.getHeader("Host"))
    if (hostProduct == null) {
      response.sendError(HttpServletResponse.SC_NOT_FOUND, "Unknown host for product routing")
      return
    }
    val clientId = cognitoClientId(cognitoJwt)
    val registered = clientRegistryHolder.findByClientId(clientId)
    if (registered == null || registered.productId != hostProduct) {
      response.sendError(HttpServletResponse.SC_FORBIDDEN, "Token does not match host product")
      return
    }
    val subject = cognitoJwt.subject?.trim().orEmpty()
    if (subject.isEmpty()) {
      response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Invalid access token subject")
      return
    }
    if (properties.revocation.enabled) {
      try {
        if (iamInternalClient.isRevoked(subject, cognitoJwt.issuedAt)) {
          response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Access revoked")
          return
        }
      } catch (ex: Exception) {
        if (properties.revocation.failClosed) {
          response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE, "Revocation service unavailable")
          return
        }
      }
    }
    val internal =
      internalJwtEncoder.mint(
        InternalAccessTokenMintRequest(
          subject = subject,
          productId = registered.productId,
          clientId = clientId,
          callerType = registered.callerType.name,
        ),
      )
    filterChain.doFilter(withBearer(request, internal), response)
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

  private fun withBearer(request: HttpServletRequest, token: String): HttpServletRequest =
    object : HttpServletRequestWrapper(request) {
      override fun getHeader(name: String): String? =
        if (name.equals(HttpHeaders.AUTHORIZATION, ignoreCase = true)) {
          "Bearer $token"
        } else {
          super.getHeader(name)
        }

      override fun getHeaders(name: String): java.util.Enumeration<String>? =
        if (name.equals(HttpHeaders.AUTHORIZATION, ignoreCase = true)) {
          java.util.Collections.enumeration(listOf("Bearer $token"))
        } else {
          super.getHeaders(name)
        }
    }
}