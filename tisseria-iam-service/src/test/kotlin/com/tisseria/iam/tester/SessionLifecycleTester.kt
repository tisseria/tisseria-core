package com.tisseria.iam.tester

import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.testutil.fluent.RefreshTesterResult

interface SessionLifecycleTester {
  fun clear()

  fun refresh(productCode: String, username: String, refreshToken: String): RefreshTesterResult

  fun logout(clientId: String, username: String)

  fun assertRefreshFails(productCode: String, username: String, refreshToken: String, expected: IamErrorCode)

  fun assertLogoutFails(clientId: String, username: String, expected: IamErrorCode)
}
