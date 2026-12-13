package com.tisseria.iam.testutil

import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.infra.primary.exception.IamExceptionAdvice
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse

object UnexpectedErrorContract {
  fun assertDoesNotLeak(causeMessage: String = "password=super-secret") {
    val response = IamExceptionAdvice().handleUnexpected(IllegalStateException(causeMessage))
    val body = response.body ?: error("missing body")
    assertEquals(500, response.statusCode.value())
    assertEquals(IamErrorCode.UNEXPECTED_ERROR.name, body["code"])
    assertEquals(IamExceptionAdvice.ERROR_REF, body["errorRef"])
    assertEquals("An unexpected error occurred", body["message"])
    assertFalse(body.containsKey("timestamp"))
    assertFalse(body.containsKey("path"))
    assertFalse(body.containsKey("error"))
    assertFalse(body.toString().contains(causeMessage))
  }
}
