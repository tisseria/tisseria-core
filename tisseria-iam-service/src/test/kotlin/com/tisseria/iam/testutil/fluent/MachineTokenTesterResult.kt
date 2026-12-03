package com.tisseria.iam.testutil.fluent

import com.tisseria.iam.domain.model.HumanLoginTokens
import org.junit.jupiter.api.Assertions.assertEquals

class MachineTokenTesterResult(private val tokens: HumanLoginTokens) {
  fun assertAccessToken(expected: String): MachineTokenTesterResult {
    assertEquals(expected, tokens.accessToken)
    return this
  }
}