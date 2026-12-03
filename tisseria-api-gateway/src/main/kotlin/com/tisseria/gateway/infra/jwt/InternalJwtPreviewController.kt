package com.tisseria.gateway.infra.jwt

import org.springframework.context.annotation.Profile
import org.springframework.http.HttpHeaders
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

// Dev local : expose le JWT minté (même logique que les routes /api) pour le backoffice.
@RestController
@Profile("local")
@RequestMapping("/dev/internal-jwt")
class InternalJwtPreviewController(
  private val exchangeService: InternalAccessTokenExchangeService,
) {

  @GetMapping("/preview", produces = ["application/json"])
  fun preview(
    @RequestHeader(HttpHeaders.AUTHORIZATION, required = false) authorization: String?,
    @RequestHeader(HttpHeaders.HOST, required = false) host: String?,
  ): ResponseEntity<InternalJwtPreviewResponse> =
    when (val outcome = exchangeService.exchange(authorization, host)) {
      is ExchangeOutcome.Success ->
        ResponseEntity.ok(
          InternalJwtPreviewResponse(
            tokenUse = "tisseria-internal",
            accessToken = outcome.token.accessToken,
            claims =
              mapOf(
                "sub" to outcome.token.subject,
                "product_id" to outcome.token.productId,
                "client_id" to outcome.token.clientId,
                "caller_type" to outcome.token.callerType,
                "token_use" to "access",
              ),
          ),
        )
      is ExchangeOutcome.Failure ->
        ResponseEntity.status(outcome.status)
          .body(
            InternalJwtPreviewResponse(
              tokenUse = "tisseria-internal",
              accessToken = null,
              claims = emptyMap(),
              error = outcome.message,
            ),
          )
    }
}

data class InternalJwtPreviewResponse(
  val tokenUse: String,
  val accessToken: String?,
  val claims: Map<String, String>,
  val error: String? = null,
)