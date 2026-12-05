package com.tisseria.iam.tester

import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.testutil.fluent.ProvisionedAccountTesterResult

interface AccountProvisioningTester {
  fun clear()

  fun givenPrincipal(productId: String)

  fun provision(clientId: String, scope: String, consumerReference: String, email: String): ProvisionedAccountTesterResult

  fun failNextMembershipSave()

  fun assertInterrupted(clientId: String, scope: String, consumerReference: String, email: String)

  fun assertSingleIdentity()

  fun assertFails(clientId: String, scope: String, consumerReference: String, email: String, expected: IamErrorCode)
}
