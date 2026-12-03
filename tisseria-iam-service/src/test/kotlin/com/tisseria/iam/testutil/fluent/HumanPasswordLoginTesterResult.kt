package com.tisseria.iam.testutil.fluent

import com.tisseria.iam.domain.model.ChallengeType
import com.tisseria.iam.domain.model.HumanLoginOutcome
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue

class HumanPasswordLoginTesterResult(
  private val outcome: HumanLoginOutcome,
  private val rawBody: String? = null,
) {
  fun assertAccessToken(expected: String): HumanPasswordLoginTesterResult {
    val tokens = (outcome as HumanLoginOutcome.Authenticated).tokens
    assertEquals(expected, tokens.accessToken)
    return this
  }

  fun assertChallenge(type: ChallengeType, reason: String? = null): HumanPasswordLoginTesterResult {
    val challenge = (outcome as HumanLoginOutcome.ChallengeRequired).challenge
    assertEquals(type, challenge.type)
    assertEquals(reason, challenge.reason)
    assertTrue(challenge.id.startsWith("ch-"))
    return this
  }

  fun assertSecretCode(expected: String): HumanPasswordLoginTesterResult {
    val challenge = (outcome as HumanLoginOutcome.ChallengeRequired).challenge
    assertEquals(expected, challenge.parameters.secretCode)
    return this
  }

  fun assertNoCognitoSessionExposed(): HumanPasswordLoginTesterResult {
    assertFalse(outcome is HumanLoginOutcome.Authenticated && rawBody?.contains("ps-") == true)
    if (outcome is HumanLoginOutcome.ChallengeRequired) {
      assertNull(outcome.challenge.parameters.secretCode?.takeIf { it.startsWith("ps-") })
      assertFalse(rawBody?.contains("ps-") == true)
      assertFalse(rawBody?.contains("\"session\"") == true)
    }
    return this
  }

  fun challengeId(): String = (outcome as HumanLoginOutcome.ChallengeRequired).challenge.id
}
