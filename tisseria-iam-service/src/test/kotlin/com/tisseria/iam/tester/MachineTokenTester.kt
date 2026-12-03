package com.tisseria.iam.tester

import com.tisseria.iam.testutil.fluent.MachineTokenTesterResult

interface MachineTokenTester {
  fun clear()
  fun issueToken(productCode: String): MachineTokenTesterResult
  fun assertUnknownProduct(productCode: String)
}