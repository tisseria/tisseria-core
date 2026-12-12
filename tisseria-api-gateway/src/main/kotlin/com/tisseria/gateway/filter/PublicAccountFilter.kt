package com.tisseria.gateway.filter

import com.tisseria.gateway.infra.account.PublicAccountService
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 30)
class PublicAccountFilter(
  private val accounts: PublicAccountService,
) : OncePerRequestFilter() {

  override fun shouldNotFilter(request: HttpServletRequest): Boolean {
    if (request.method != HttpMethod.POST.name()) {
      return true
    }
    val path = request.requestURI.orEmpty()
    return path != "/signup" && PublicAccountService.iamLoginPath(path) == null
  }

  override fun doFilterInternal(
    request: HttpServletRequest,
    response: HttpServletResponse,
    filterChain: FilterChain,
  ) {
    val body = request.inputStream.readAllBytes()
    val outcome =
      if (request.requestURI == "/signup") {
        accounts.signup(request.getHeader("Host"), body)
      } else {
        accounts.login(
          host = request.getHeader("Host"),
          requestPath = request.requestURI,
          body = body,
          tenantId = request.getHeader("X-Tisseria-Tenant-Id"),
        )
      }
    response.status = outcome.status
    response.contentType = MediaType.APPLICATION_JSON_VALUE
    response.writer.write(outcome.body)
  }
}
