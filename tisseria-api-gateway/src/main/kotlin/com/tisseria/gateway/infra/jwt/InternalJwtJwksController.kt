package com.tisseria.gateway.infra.jwt

import com.tisseria.iam.lib.jwt.TisseriaInternalJwtEncoder
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean
import org.springframework.http.MediaType
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@ConditionalOnBean(TisseriaInternalJwtEncoder::class)
class InternalJwtJwksController(
  private val encoder: TisseriaInternalJwtEncoder,
) {
  @GetMapping("/.well-known/jwks.json", produces = [MediaType.APPLICATION_JSON_VALUE])
  fun jwks(): String = encoder.publicJwkSetJson()
}