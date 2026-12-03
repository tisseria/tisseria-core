package com.tisseria.iam.usecase

import com.tisseria.iam.tester.AuthenticationContextTester
import com.tisseria.iam.testutil.fixture.AuthenticationContextFixtures
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

abstract class AuthenticationContextUseCase {
  protected abstract val tester: AuthenticationContextTester

  @BeforeEach
  fun reset() = tester.clear()

  @Test
  fun `AUTH-01 GET auth me returns tisseria identity from Cognito access token claims`() {
    // GIVEN
    val expectedUser = AuthenticationContextFixtures.expectedAliceUser()
    val expectedJson = AuthenticationContextFixtures.aliceAuthMeJson()

    // WHEN
    val outcome = tester.getAuthMe()

    // THEN
    outcome
      .assertMatchesExpected(expectedUser)
      .assertMatchesJsonDocument(expectedJson)
  }

  @Test
  fun `AUTH-03 id token (token_use=id) is rejected with INVALID_TOKEN_USE`() {
    // WHEN / THEN
    tester.assertInvalidTokenUse()
  }

  @Test
  fun `AUTH-04 unregistered human client_id yields UNKNOWN_CLIENT`() {
    // WHEN / THEN
    tester.assertUnknownHumanClient()
  }
}