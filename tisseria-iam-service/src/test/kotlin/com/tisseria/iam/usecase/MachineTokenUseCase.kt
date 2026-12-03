package com.tisseria.iam.usecase

import com.tisseria.iam.tester.MachineTokenTester
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

abstract class MachineTokenUseCase {
  protected abstract val tester: MachineTokenTester

  @BeforeEach
  fun reset() = tester.clear()

  @Test
  fun `M2M-01 issue token returns Cognito access token for registered product`() {
    tester.issueToken("tisseria").assertAccessToken("machine-access-token")
  }

  @Test
  fun `M2M-02 unknown product is rejected with UNKNOWN_PRODUCT`() {
    tester.assertUnknownProduct("unknown")
  }
}