package com.tisseria.iam.usecase

import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.tester.ProductRoleTester
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

abstract class ProductRoleUseCase {
  protected abstract val tester: ProductRoleTester

  @BeforeEach
  fun reset() = tester.clear()

  @Test
  fun `a new role copies the commercial feature and rejects an unknown permission`() {
    tester.givenIdentity("sub-ada", "user-ada")
    tester.givenGovernor()
    tester.givenCatalog("1.0.2", mapOf("leases-read" to null, "reports-export" to "REPORTING"))

    tester.create("MANAGER", "Manager", listOf("leases-read", "reports-export"))
      .assertCode("MANAGER")
      .assertVersion("1.0.2")
      .assertPlain("leases-read")
      .assertCommercial("reports-export", "REPORTING")

    tester.assertCreateFails("BROKEN", "Broken", listOf("not-a-permission"), IamErrorCode.UNKNOWN_PERMISSION)
  }

  @Test
  fun `the same code or the same name in the product conflicts`() {
    tester.givenIdentity("sub-ada", "user-ada")
    tester.givenGovernor()
    tester.givenCatalog("1.0.2", mapOf("leases-read" to null))
    tester.create("MANAGER", "Manager", listOf("leases-read"))

    tester.assertCreateFails("MANAGER", "Another", listOf("leases-read"), IamErrorCode.ROLE_CONFLICT)
    tester.assertCreateFails("OTHER", "Manager", listOf("leases-read"), IamErrorCode.ROLE_CONFLICT)
  }

  @Test
  fun `a later catalog version leaves the copied commercial feature in place`() {
    tester.givenIdentity("sub-ada", "user-ada")
    tester.givenGovernor()
    tester.givenCatalog("1.0.2", mapOf("reports-export" to "REPORTING"))
    tester.create("MANAGER", "Manager", listOf("reports-export"))
    tester.givenHolder("tenant-north", "user-ada", setOf("OWNER", "MANAGER"))

    tester.givenCatalog("1.0.3", mapOf("reports-export" to null, "payments-read" to null))

    tester.read("MANAGER")
      .assertVersion("1.0.2")
      .assertPermissions("reports-export")
      .assertCommercial("reports-export", "REPORTING")
    tester.assertRestricted("reports-export")
  }

  @Test
  fun `changing a role notifies every active member who still holds it`() {
    tester.givenIdentity("sub-ada", "user-ada")
    tester.givenGovernor()
    tester.givenCatalog("1.0.2", mapOf("leases-read" to null, "reports-export" to "REPORTING"))
    tester.create("MANAGER", "Manager", listOf("leases-read"))
    tester.givenHolder("tenant-north", "user-paul", setOf("MANAGER"))
    tester.givenHolder("tenant-south", "user-paul", setOf("MANAGER"), active = false)
    tester.givenHolder("tenant-west", "user-ida", setOf("OWNER"))

    tester.replace("MANAGER", "Manager", listOf("reports-export"))
      .assertCommercial("reports-export", "REPORTING")

    tester.assertInvalidated("tenant-north", "user-paul")
    tester.assertNotInvalidated("tenant-south", "user-paul")
    tester.assertNotInvalidated("tenant-west", "user-ida")
    tester.assertHolderStillHas("tenant-north", "user-paul", "MANAGER")
  }
}
