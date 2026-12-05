package com.tisseria.iam.tester

import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.testutil.fluent.ProductRoleTesterResult

interface ProductRoleTester {
  fun clear()

  fun givenIdentity(subject: String, userId: String)

  fun givenCatalog(version: String, permissions: Map<String, String?>)

  fun givenGovernor()

  fun givenHolder(tenantId: String, userId: String, roleCodes: Set<String>, active: Boolean = true)

  fun create(code: String, name: String, permissions: List<String>, description: String = ""): ProductRoleTesterResult

  fun replace(code: String, name: String, permissions: List<String>, description: String = ""): ProductRoleTesterResult

  fun read(code: String): ProductRoleTesterResult

  fun assertCreateFails(code: String, name: String, permissions: List<String>, error: IamErrorCode)

  fun assertReplaceFails(code: String, name: String, permissions: List<String>, error: IamErrorCode)

  fun assertInvalidated(tenantId: String, userId: String)

  fun assertNotInvalidated(tenantId: String, userId: String)

  fun assertHolderStillHas(tenantId: String, userId: String, roleCode: String)

  fun assertRestricted(permission: String)
}
