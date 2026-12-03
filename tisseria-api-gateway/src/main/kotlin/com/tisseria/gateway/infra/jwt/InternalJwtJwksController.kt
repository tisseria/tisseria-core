package com.tisseria.gateway.infra.jwt

import com.tisseria.iam.lib.jwt.TisseriaInternalJwtEncoder
import org.springframework.beans.factory.ObjectProvider
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

@RestController
class InternalJwtJwksController(
  private val encoder: ObjectProvider<TisseriaInternalJwtEncoder>,
) {
  @GetMapping("/.well-known/jwks.json", produces = [MediaType.APPLICATION_JSON_VALUE])
  fun jwks(): ResponseEntity<String> =
    encoder.ifAvailable?.let { ResponseEntity.ok(it.publicJwkSetJson()) }
      ?: ResponseEntity.notFound().build()
}