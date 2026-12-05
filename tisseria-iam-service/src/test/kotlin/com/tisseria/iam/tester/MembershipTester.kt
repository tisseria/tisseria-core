package com.tisseria.iam.tester

import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.model.ProductIdentityMapping
import com.tisseria.iam.testutil.fluent.MembershipListTesterResult
import com.tisseria.iam.testutil.fluent.MembershipTesterResult

interface MembershipTester {
  fun clear()

  fun givenKnownRole(
    productId: String,
    role: String,
    permissions: Set<String> = emptySet(),
    principal: Boolean = false,
  )

  fun givenIdentity(mapping: ProductIdentityMapping)

  fun create(
    clientId: String,
    subject: String,
    tenantId: String,
    userId: String,
    roles: Set<String>,
  ): MembershipTesterResult

  fun list(clientId: String, subject: String, tenantId: String): MembershipListTesterResult

  fun get(clientId: String, subject: String, tenantId: String, userId: String): MembershipTesterResult

  fun suspend(clientId: String, subject: String, tenantId: String, userId: String): MembershipTesterResult

  fun activate(clientId: String, subject: String, tenantId: String, userId: String): MembershipTesterResult

  fun remove(clientId: String, subject: String, tenantId: String, userId: String): MembershipTesterResult

  fun replaceRoles(
    clientId: String,
    subject: String,
    tenantId: String,
    userId: String,
    roles: Set<String>,
  ): MembershipTesterResult

  fun assertCreateFails(
    clientId: String,
    subject: String,
    tenantId: String,
    userId: String,
    roles: Set<String>,
    expected: IamErrorCode,
  )

  fun assertSuspendFails(
    clientId: String,
    subject: String,
    tenantId: String,
    userId: String,
    expected: IamErrorCode,
  )

  fun assertRemoveFails(
    clientId: String,
    subject: String,
    tenantId: String,
    userId: String,
    expected: IamErrorCode,
  )

  fun assertReplaceRolesFails(
    clientId: String,
    subject: String,
    tenantId: String,
    userId: String,
    roles: Set<String>,
    expected: IamErrorCode,
  )

  fun assertGetFails(
    clientId: String,
    subject: String,
    tenantId: String,
    userId: String,
    expected: IamErrorCode,
  )

  fun assertProjection(productId: String, tenantId: String, userId: String, active: Boolean)

  fun assertInvalidations(productId: String, tenantId: String, userId: String, reasons: List<String>)

  fun assertNoInvalidation(productId: String, tenantId: String, userId: String)
}
