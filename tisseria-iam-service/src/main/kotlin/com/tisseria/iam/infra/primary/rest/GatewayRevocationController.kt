package com.tisseria.iam.infra.primary.rest

import com.tisseria.iam.application.workflow.AccountAccessGuard
import com.tisseria.iam.application.workflow.GatewayInternalService
import com.tisseria.iam.infra.security.toUserTokenClaims
import org.springframework.http.ResponseEntity
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.time.Instant

data class GatewayRevocationResponse(
  val revoked: Boolean,
)

@RestController
@RequestMapping("/internal/v1/revocations")
class GatewayRevocationController(
  private val gatewayInternalService: GatewayInternalService,
  private val accountAccessGuard: AccountAccessGuard,
) {
  @GetMapping("/check")
  fun check(
    @RequestParam subject: String,
    @RequestParam issuedAt: Instant?,
  ): ResponseEntity<GatewayRevocationResponse> {
    gatewayInternalService.authorizeMachineCaller(currentJwt().token.toUserTokenClaims())
    val revoked =
      runCatching {
        accountAccessGuard.assertTokenAllowed(null, subject, issuedAt)
        false
      }.getOrElse { true }
    return ResponseEntity.ok(GatewayRevocationResponse(revoked))
  }

  private fun currentJwt(): JwtAuthenticationToken {
    val authentication = SecurityContextHolder.getContext().authentication
    require(authentication is JwtAuthenticationToken) {
      "Expected JWT authentication"
    }
    return authentication
  }
}
