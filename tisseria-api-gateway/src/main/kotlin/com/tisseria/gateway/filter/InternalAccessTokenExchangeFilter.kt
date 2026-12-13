package com.tisseria.gateway.filter

import com.tisseria.gateway.infra.access.AccessContextLoader
import com.tisseria.gateway.infra.jwt.ExchangeOutcome
import com.tisseria.gateway.infra.jwt.InternalAccessTokenExchangeService
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletRequestWrapper
import jakarta.servlet.http.HttpServletResponse
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.http.HttpHeaders
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 40)
class InternalAccessTokenExchangeFilter(
  private val exchangeService: InternalAccessTokenExchangeService,
  private val accessContexts: AccessContextLoader,
) : OncePerRequestFilter() {

  override fun shouldNotFilter(request: HttpServletRequest): Boolean {
    val path = request.requestURI.orEmpty()
    return path.startsWith("/auth/") ||
      path.startsWith("/access/") ||
      path == "/provisioning" ||
      path == "/signup" ||
      path.startsWith("/actuator/") ||
      path.startsWith("/.well-known/") ||
      path.startsWith("/dev/")
  }

  override fun doFilterInternal(
    request: HttpServletRequest,
    response: HttpServletResponse,
    filterChain: FilterChain,
  ) {
    when (
      val outcome =
        exchangeService.exchange(
          authorizationHeader = request.getHeader(HttpHeaders.AUTHORIZATION),
          hostHeader = request.getHeader("Host"),
          tenantHeader = request.getHeader("X-Tisseria-Tenant-Id"),
          requestPath = request.requestURI,
        )
    ) {
      is ExchangeOutcome.Success -> {
        val context =
          if (request.requestURI.orEmpty().startsWith("/api/")) {
            val human = bearerValue(request.getHeader(HttpHeaders.AUTHORIZATION))
            val tenant = request.getHeader("X-Tisseria-Tenant-Id")
            if (human != null && !tenant.isNullOrBlank()) {
              accessContexts.load(human, outcome.token.productId, outcome.token.subject, tenant)
            } else {
              null
            }
          } else {
            null
          }
        filterChain.doFilter(forwarded(request, outcome.token.accessToken, context), response)
      }
      is ExchangeOutcome.Failure -> response.sendError(outcome.status, outcome.message)
    }
  }

  private fun forwarded(request: HttpServletRequest, token: String, context: String?): HttpServletRequest =
    object : HttpServletRequestWrapper(request) {
      override fun getHeader(name: String): String? =
        when {
          name.equals(HttpHeaders.AUTHORIZATION, ignoreCase = true) -> "Bearer $token"
          context != null && name.equals(AccessContextLoader.HEADER, ignoreCase = true) -> context
          else -> super.getHeader(name)
        }

      override fun getHeaders(name: String): java.util.Enumeration<String> =
        when {
          name.equals(HttpHeaders.AUTHORIZATION, ignoreCase = true) ->
            java.util.Collections.enumeration(listOf("Bearer $token"))
          context != null && name.equals(AccessContextLoader.HEADER, ignoreCase = true) ->
            java.util.Collections.enumeration(listOf(context))
          else -> super.getHeaders(name)
        }

      override fun getHeaderNames(): java.util.Enumeration<String> {
        val names = super.getHeaderNames()?.toList().orEmpty().toMutableList()
        if (context != null && names.none { it.equals(AccessContextLoader.HEADER, ignoreCase = true) }) {
          names.add(AccessContextLoader.HEADER)
        }
        return java.util.Collections.enumeration(names)
      }
    }

  private fun bearerValue(header: String?): String? {
    if (header.isNullOrBlank() || !header.startsWith("Bearer ", ignoreCase = true)) {
      return null
    }
    return header.substring(7).trim().takeIf { it.isNotEmpty() }
  }
}