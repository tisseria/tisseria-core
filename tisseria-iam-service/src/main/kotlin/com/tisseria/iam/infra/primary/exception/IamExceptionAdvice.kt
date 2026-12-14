package com.tisseria.iam.infra.primary.exception

import com.tisseria.iam.domain.exception.ClientFailures
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import org.slf4j.LoggerFactory
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.access.AccessDeniedException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
class IamExceptionAdvice {

    @ExceptionHandler(IamException::class)
    fun handle(ex: IamException): ResponseEntity<Map<String, Any>> {
        if (ex.code == IamErrorCode.UNEXPECTED_ERROR) {
            log.error("iam.request.failed code={} status=500", ex.code, ex)
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(unexpectedBody())
        }
        val status = statusFor(ex.code)
        if (status.is5xxServerError) {
            log.error("iam.request.failed code={} status={}", ex.code, status.value(), ex)
        } else {
            log.warn("iam.request.rejected code={} status={} reason={}", ex.code, status.value(), ex.message)
        }
        val publicMessage = ClientFailures.message(ex.code, ex.message)
        val body: Map<String, Any> =
            if (authenticationFailure(ex.code)) {
                mapOf(
                    "status" to "AUTHENTICATION_FAILED",
                    "error" to mapOf("code" to ex.code.name, "message" to publicMessage),
                )
            } else {
                mapOf("code" to ex.code.name, "message" to publicMessage)
            }
        return ResponseEntity.status(status).body(body)
    }

    @ExceptionHandler(AccessDeniedException::class)
    fun handleAccessDenied(ex: AccessDeniedException): ResponseEntity<Map<String, Any>> {
        log.warn("iam.request.rejected code={} status=403 reason={}", IamErrorCode.ACCESS_DENIED, ex.message)
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(
            mapOf(
                "code" to IamErrorCode.ACCESS_DENIED.name,
                "message" to ClientFailures.NOT_AUTHORIZED,
            ),
        )
    }

    @ExceptionHandler(Exception::class)
    fun handleUnexpected(ex: Exception): ResponseEntity<Map<String, Any>> {
        log.error("iam.request.failed code={} status=500", IamErrorCode.UNEXPECTED_ERROR, ex)
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(unexpectedBody())
    }

    private fun statusFor(code: IamErrorCode): HttpStatus =
        when (code) {
            IamErrorCode.INVALID_CREDENTIALS, IamErrorCode.ACCESS_REVOKED -> HttpStatus.UNAUTHORIZED
            IamErrorCode.INVALID_CODE,
            IamErrorCode.INVALID_CHALLENGE_RESPONSE,
            IamErrorCode.INVALID_REQUEST,
            -> HttpStatus.BAD_REQUEST
            IamErrorCode.IDENTITY_NOT_FOUND,
            IamErrorCode.MEMBERSHIP_NOT_FOUND,
            IamErrorCode.ROLE_NOT_FOUND,
            -> HttpStatus.NOT_FOUND
            IamErrorCode.MEMBERSHIP_CONFLICT,
            IamErrorCode.LAST_OWNER_PROTECTED,
            IamErrorCode.UNKNOWN_ROLE,
            IamErrorCode.UNKNOWN_PERMISSION,
            IamErrorCode.ROLE_CONFLICT,
            IamErrorCode.GRANT_CONFLICT,
            -> HttpStatus.CONFLICT
            IamErrorCode.CHALLENGE_INVALID_OR_EXPIRED -> HttpStatus.GONE
            IamErrorCode.TOO_MANY_REQUESTS -> HttpStatus.TOO_MANY_REQUESTS
            IamErrorCode.IDENTITY_PROVIDER_ERROR -> HttpStatus.BAD_GATEWAY
            IamErrorCode.ACCESS_CONTEXT_UNAVAILABLE,
            IamErrorCode.CATALOG_UNAVAILABLE,
            -> HttpStatus.SERVICE_UNAVAILABLE
            IamErrorCode.UNEXPECTED_ERROR -> HttpStatus.INTERNAL_SERVER_ERROR
            IamErrorCode.UNKNOWN_PRODUCT,
            IamErrorCode.AUTH_CHALLENGE_REQUIRED,
            IamErrorCode.AUTH_FLOW_NOT_ENABLED,
            IamErrorCode.INVALID_TOKEN_USE,
            IamErrorCode.UNKNOWN_CLIENT,
            IamErrorCode.INVALID_CLIENT_TYPE,
            IamErrorCode.INSUFFICIENT_SCOPE,
            IamErrorCode.ACCESS_DENIED,
            IamErrorCode.CHALLENGE_NOT_ENABLED,
            IamErrorCode.UNSUPPORTED_CHALLENGE,
            IamErrorCode.PASSWORD_RESET_REQUIRED,
            -> HttpStatus.FORBIDDEN
        }

    private fun authenticationFailure(code: IamErrorCode): Boolean =
        when (code) {
            IamErrorCode.INVALID_CREDENTIALS,
            IamErrorCode.INVALID_CODE,
            IamErrorCode.INVALID_CHALLENGE_RESPONSE,
            IamErrorCode.CHALLENGE_INVALID_OR_EXPIRED,
            IamErrorCode.CHALLENGE_NOT_ENABLED,
            IamErrorCode.UNSUPPORTED_CHALLENGE,
            IamErrorCode.TOO_MANY_REQUESTS,
            IamErrorCode.IDENTITY_PROVIDER_ERROR,
            IamErrorCode.ACCESS_REVOKED,
            IamErrorCode.PASSWORD_RESET_REQUIRED,
            IamErrorCode.AUTH_FLOW_NOT_ENABLED,
            IamErrorCode.AUTH_CHALLENGE_REQUIRED,
            -> true
            else -> false
        }

    companion object {
        const val ERROR_REF = "ERR-001"
        private val log = LoggerFactory.getLogger(IamExceptionAdvice::class.java)

        fun unexpectedBody(): Map<String, Any> =
            mapOf(
                "code" to IamErrorCode.UNEXPECTED_ERROR.name,
                "message" to "An unexpected error occurred",
                "errorRef" to ERROR_REF,
            )
    }
}
