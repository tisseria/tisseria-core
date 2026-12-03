package com.tisseria.iam.usecase

import com.tisseria.iam.tester.AuthenticationContextHttpTester
import org.junit.jupiter.api.Test

/**
 * 401 avant le delegate : validé uniquement en IT (integration-stack.md — sécurité transport).
 */
abstract class AuthenticationContextTransportUseCase {
  protected abstract val httpTester: AuthenticationContextHttpTester

  @Test
  fun `AUTH-02 GET auth me without bearer token yields 401 Unauthorized`() {
    // WHEN / THEN
    httpTester.assertUnauthorized()
  }
}