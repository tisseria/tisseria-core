package com.tisseria.iam.infra.security

import com.tisseria.iam.application.workflow.AccountAccessGuard
import com.tisseria.iam.domain.exception.AuthenticationFailures
import com.tisseria.iam.domain.exception.IamException
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.web.filter.OncePerRequestFilter

class RevokedSessionFilter(
  private val accessGuard: AccountAccessGuard,
) : OncePerRequestFilter() {
  override fun doFilterInternal(
    request: HttpServletRequest,
    response: HttpServletResponse,
    filterChain: FilterChain,
  ) {
    val authentication = SecurityContextHolder.getContext().authentication
    if (authentication is JwtAuthenticationToken) {
      val claims = authentication.token.toUserTokenClaims()
      try {
        accessGuard.assertTokenAllowed(claims.username, claims.subject, claims.issuedAt)
      } catch (ex: IamException) {
        response.status = HttpServletResponse.SC_UNAUTHORIZED
        response.contentType = "application/json"
        response.writer.write(
          """{"status":"AUTHENTICATION_FAILED","error":{"code":"${ex.code.name}","message":"${AuthenticationFailures.ACCESS_REVOKED_MESSAGE}"}}""",
        )
        return
      }
    }
    filterChain.doFilter(request, response)
  }
}
