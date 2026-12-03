package com.tisseria.iam.tester.unit

import com.tisseria.iam.application.workflow.AccountAccessGuard
import com.tisseria.iam.application.workflow.AuthenticationContextService
import com.tisseria.iam.infra.secondary.session.InMemoryAccountSecurityStateStore
import com.tisseria.iam.domain.model.UserTokenClaims
import com.tisseria.iam.infra.secondary.inmemory.InMemoryHumanClientProductRegistry
import com.tisseria.iam.infra.secondary.inmemory.InMemoryMachineClientProductRegistry
import com.tisseria.iam.tester.AuthenticationContextTester
import com.tisseria.iam.testutil.fixture.AuthenticationContextFixtures
import com.tisseria.iam.testutil.fluent.AuthenticationContextTesterResult

class AuthenticationContextUnitTester : AuthenticationContextTester {

  private val api =
    AuthenticationContextService(
      humanClientRegistry =
        InMemoryHumanClientProductRegistry(
          AuthenticationContextFixtures.registeredHumanClientsForTests(),
        ),
      machineClientRegistry = InMemoryMachineClientProductRegistry(emptyMap()),
      accessGuard = AccountAccessGuard(InMemoryAccountSecurityStateStore()),
    )

  override fun clear() = Unit

  override fun getAuthMe(): AuthenticationContextTesterResult =
    resolveAuthMeFromClaims(AuthenticationContextFixtures.aliceAccessTokenClaims())

  override fun resolveAuthMeFromClaims(claims: UserTokenClaims): AuthenticationContextTesterResult {
    val user = api.resolveFromTokenClaims(claims)
    return AuthenticationContextTesterResult(user)
  }
}