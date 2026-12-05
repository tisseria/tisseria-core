package com.tisseria.iam.usecase

import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.tester.SessionLifecycleTester
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

abstract class SessionLifecycleUseCase {
  protected abstract val tester: SessionLifecycleTester

  @BeforeEach
  fun reset() = tester.clear()

  @Test
  fun `a human refresh returns a new access token and logout rejects the next refresh`() {
    tester.refresh("tisseria", ALICE, "refresh:$ALICE").assertRenewed()
    tester.logout(TISSERIA_HUMAN, ALICE)
    tester.assertRefreshFails("tisseria", ALICE, "refresh:$ALICE", IamErrorCode.INVALID_CREDENTIALS)
  }

  @Test
  fun `an unknown refresh token is rejected`() {
    tester.assertRefreshFails("tisseria", ALICE, "not-a-refresh-token", IamErrorCode.INVALID_CREDENTIALS)
  }

  @Test
  fun `a machine token cannot log out`() {
    tester.assertLogoutFails(TISSERIA_MACHINE, ALICE, IamErrorCode.INVALID_CLIENT_TYPE)
  }

  companion object {
    private const val ALICE = "alice@tisseria.example"
    private const val TISSERIA_HUMAN = "6e2bvc08qgssveafoh8mpgkaqa"
    private const val TISSERIA_MACHINE = "2hppfq6s3otnsknahm74e0uric"
  }
}
