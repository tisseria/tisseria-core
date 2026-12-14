package com.tisseria.iam.tester.unit

import com.tisseria.iam.application.workflow.AccountAccessGuard
import com.tisseria.iam.application.workflow.AuthenticationContextService
import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.domain.model.UserTokenClaims
import com.tisseria.iam.infra.secondary.inmemory.InMemoryHumanClientProductRegistry
import com.tisseria.iam.infra.secondary.inmemory.InMemoryMachineClientProductRegistry
import com.tisseria.iam.infra.secondary.inmemory.InMemoryMembershipStore
import com.tisseria.iam.infra.secondary.session.InMemoryAccountSecurityStateStore
import com.tisseria.iam.tester.AuthenticationContextTester
import com.tisseria.iam.testutil.fixture.AuthenticationContextFixtures
import com.tisseria.iam.testutil.fluent.AuthenticationContextTesterResult

class AuthenticationContextUnitTester : AuthenticationContextTester {

  private val memberships = InMemoryMembershipStore()

  private val api =
    AuthenticationContextService(
      humanClientRegistry =
        InMemoryHumanClientProductRegistry(
          AuthenticationContextFixtures.registeredHumanClientsForTests(),
        ),
      machineClientRegistry = InMemoryMachineClientProductRegistry(emptyMap()),
      accessGuard = AccountAccessGuard(InMemoryAccountSecurityStateStore()),
      memberships = memberships,
    )

  override fun clear() {
    memberships.clear()
  }

  override fun getAuthMe(): AuthenticationContextTesterResult =
    resolveAuthMeFromClaims(AuthenticationContextFixtures.aliceAccessTokenClaims())

  override fun givenMembership(membership: Membership) {
    memberships.save(membership)
  }

  override fun authMe(claims: UserTokenClaims, tenantId: String?): AuthenticationContextTesterResult =
    AuthenticationContextTesterResult(api.resolveFromTokenClaims(claims, tenantId))

  override fun resolveAuthMeFromClaims(claims: UserTokenClaims): AuthenticationContextTesterResult {
    val user = api.resolveFromTokenClaims(claims)
    return AuthenticationContextTesterResult(user)
  }
}