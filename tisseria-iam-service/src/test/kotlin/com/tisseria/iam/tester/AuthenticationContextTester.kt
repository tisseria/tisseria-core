package com.tisseria.iam.tester

import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.domain.model.UserTokenClaims
import com.tisseria.iam.testutil.fixture.AuthenticationContextFixtures
import com.tisseria.iam.testutil.fluent.AuthenticationContextTesterResult

interface AuthenticationContextTester {

  /** Pas de store mutable en UT ; no-op documenté en IT (jwt MockMvc par requête). */
  fun clear()

  fun getAuthMe(): AuthenticationContextTesterResult

  fun givenMembership(membership: Membership)

  fun authMe(claims: UserTokenClaims, tenantId: String? = null): AuthenticationContextTesterResult

  /**
   * Chemin domaine explicite (UT + helpers). L’IT surcharge les erreurs en HTTP si besoin.
   */
  fun resolveAuthMeFromClaims(claims: UserTokenClaims): AuthenticationContextTesterResult

  /**
   * Défaut catalogue : exception domaine. [com.tisseria.iam.tester.integration.AuthenticationContextIntegrationTester]
   * surcharge via MockMvc + contrat JSON.
   */
  fun assertInvalidTokenUse() {
    try {
      resolveAuthMeFromClaims(AuthenticationContextFixtures.idTokenClaims())
    } catch (e: IamException) {
      check(e.code == IamErrorCode.INVALID_TOKEN_USE)
      return
    }
    error("Expected INVALID_TOKEN_USE")
  }

  fun assertUnknownHumanClient() {
    try {
      resolveAuthMeFromClaims(AuthenticationContextFixtures.unknownHumanClientClaims())
    } catch (e: IamException) {
      check(e.code == IamErrorCode.UNKNOWN_CLIENT)
      return
    }
    error("Expected UNKNOWN_CLIENT")
  }
}