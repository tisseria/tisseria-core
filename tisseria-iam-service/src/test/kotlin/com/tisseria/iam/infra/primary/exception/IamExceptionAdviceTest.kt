package com.tisseria.iam.infra.primary.exception

import com.tisseria.iam.domain.exception.ClientFailures
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import org.springframework.security.access.AccessDeniedException

class IamExceptionAdviceTest {
  private val advice = IamExceptionAdvice()

  @Test
  fun `ACCESS_DENIED does not leak grant administration internals`() {
    val response =
      advice.handle(IamException(IamErrorCode.ACCESS_DENIED, "Outside grant administration scope"))
    val body = response.body ?: error("missing body")
    assertEquals(403, response.statusCode.value())
    assertEquals(IamErrorCode.ACCESS_DENIED.name, body["code"])
    assertEquals(ClientFailures.NOT_AUTHORIZED, body["message"])
    assertFalse(body.toString().contains("grant administration"))
  }

  @Test
  fun `Spring access denied does not leak provider message`() {
    val response = advice.handleAccessDenied(AccessDeniedException("Missing effective permission"))
    val body = response.body ?: error("missing body")
    assertEquals(403, response.statusCode.value())
    assertEquals(ClientFailures.NOT_AUTHORIZED, body["message"])
    assertFalse(body.toString().contains("Missing effective permission"))
  }
}
