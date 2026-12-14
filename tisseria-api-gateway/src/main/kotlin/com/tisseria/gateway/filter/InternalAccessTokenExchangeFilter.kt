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
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter
import tools.jackson.databind.ObjectMapper

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 40)
class InternalAccessTokenExchangeFilter(
  private val exchangeService: InternalAccessTokenExchangeService,
  private val objectMapper: ObjectMapper,
) : OncePerRequestFilter() {

  override fun shouldNotFilter(request: HttpServletRequest): Boolean {
    val path = request.requestURI.orEmpty()
    return path.startsWith("/auth/") ||
      path.startsWith("/access/") ||
      path == "/provisioning" ||
      path == "/signup" ||
      path.startsWith("/actuator/") ||
      path.startsWith("/.well-known/") ||
      path.startsWith("/dev/") ||
      path == "/error"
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
          productHeader = request.getHeader("X-Tisseria-Product"),
        )
    ) {
      is ExchangeOutcome.Success ->
        filterChain.doFilter(forwarded(request, outcome.token.accessToken, outcome.token.accessContext), response)
      is ExchangeOutcome.Failure -> refuse(response, outcome)
    }
  }

  private fun refuse(response: HttpServletResponse, failure: ExchangeOutcome.Failure) {
    response.status = failure.status
    response.contentType = MediaType.APPLICATION_JSON_VALUE
    response.writer.write(
      objectMapper.writeValueAsString(mapOf("code" to failureCode(failure.status), "message" to failure.message)),
    )
  }

  private fun failureCode(status: Int): String =
    when (status) {
      401 -> "INVALID_TOKEN"
      403 -> "ACCESS_DENIED"
      404 -> "UNKNOWN_HOST"
      else -> "SERVICE_UNAVAILABLE"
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

}