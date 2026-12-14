package com.tisseria.iam.lib.access

import com.tisseria.iam.lib.account.AccountJson
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.slf4j.LoggerFactory
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.web.access.AccessDeniedHandler
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

internal object AccessDenial {
  const val CODE = "ACCESS_DENIED"
  private val log = LoggerFactory.getLogger("com.tisseria.iam.lib.access")

  fun reason(ex: AccessDeniedException): String = ex.message?.trim()?.takeIf { it.isNotEmpty() } ?: "Access denied"

  fun body(ex: AccessDeniedException, path: String): Map<String, String> {
    val reason = reason(ex)
    log.warn("tisseria.access.denied path={} reason={}", path, reason)
    return mapOf("code" to CODE, "message" to reason)
  }
}

/** A service that words its own refusals declares an advice with a higher precedence. */
@RestControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE)
class TisseriaAccessDeniedAdvice {
  @ExceptionHandler(AccessDeniedException::class)
  fun denied(ex: AccessDeniedException, request: HttpServletRequest): ResponseEntity<Map<String, String>> =
    ResponseEntity.status(HttpStatus.FORBIDDEN)
      .contentType(MediaType.APPLICATION_JSON)
      .body(AccessDenial.body(ex, request.requestURI))
}

class TisseriaAccessDeniedHandler : AccessDeniedHandler {
  override fun handle(
    request: HttpServletRequest,
    response: HttpServletResponse,
    accessDeniedException: AccessDeniedException,
  ) {
    if (response.isCommitted) return
    response.status = HttpStatus.FORBIDDEN.value()
    response.contentType = MediaType.APPLICATION_JSON_VALUE
    response.characterEncoding = Charsets.UTF_8.name()
    response.writer.write(AccountJson.obj(AccessDenial.body(accessDeniedException, request.requestURI)))
  }
}
