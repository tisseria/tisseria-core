package com.tisseria.gateway.filter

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
) : OncePerRequestFilter() {

  override fun shouldNotFilter(request: HttpServletRequest): Boolean {
    val path = request.requestURI.orEmpty()
    return path.startsWith("/auth/") ||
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
        )
    ) {
      is ExchangeOutcome.Success -> filterChain.doFilter(withBearer(request, outcome.token.accessToken), response)
      is ExchangeOutcome.Failure -> response.sendError(outcome.status, outcome.message)
    }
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