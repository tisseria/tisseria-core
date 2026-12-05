package com.tisseria.iam.usecase

import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.model.MembershipOrigin
import com.tisseria.iam.domain.model.MembershipState
import com.tisseria.iam.infra.security.MembershipPermissions
import com.tisseria.iam.domain.model.ProductIdentityMapping
import com.tisseria.iam.tester.MembershipTester
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

abstract class MembershipUseCase {
  protected abstract val tester: MembershipTester

  @BeforeEach
  fun reset() = tester.clear()

  @Test
  fun `the same person in two products keeps two memberships and one suspension does not affect the other`() {
    knownRoles("escalia")
    knownRoles("tisseria")
    tester.givenIdentity(ProductIdentityMapping("escalia", "sub-ada", "user-ada"))
    tester.givenIdentity(ProductIdentityMapping("escalia", "sub-ben", "user-ben"))
    tester.givenIdentity(ProductIdentityMapping("tisseria", "sub-ada", "user-ada"))

    tester.create(ESCALIA, "sub-ada", TENANT, "user-ada", setOf("OWNER"))
      .assertLocated("escalia", TENANT, "user-ada")
      .assertState(MembershipState.ACTIVE)
      .assertRoles("OWNER")
      .assertOrigin(MembershipOrigin.ACCOUNT_OPENING)
    tester.create(ESCALIA, "sub-ada", TENANT, "user-ben", setOf("OWNER"))
      .assertOrigin(MembershipOrigin.GRANTED)
    tester.create(TISSERIA, "sub-ada", TENANT, "user-ada", setOf("OWNER"))
      .assertLocated("tisseria", TENANT, "user-ada")
      .assertRoles("OWNER")

    tester.assertProjection("escalia", TENANT, "user-ada", active = true)
    tester.assertProjection("tisseria", TENANT, "user-ada", active = true)

    tester.suspend(ESCALIA, "sub-ben", TENANT, "user-ada")
      .assertLocated("escalia", TENANT, "user-ada")
      .assertState(MembershipState.SUSPENDED)

    tester.assertProjection("escalia", TENANT, "user-ada", active = false)
    tester.assertProjection("tisseria", TENANT, "user-ada", active = true)

    tester.activate(ESCALIA, "sub-ben", TENANT, "user-ada").assertState(MembershipState.ACTIVE)
    tester.remove(ESCALIA, "sub-ben", TENANT, "user-ada").assertState(MembershipState.REMOVED)
    tester.assertGetFails(ESCALIA, "sub-ben", TENANT, "user-ada", IamErrorCode.MEMBERSHIP_NOT_FOUND)
    tester.assertProjection("escalia", TENANT, "user-ada", active = false)
    tester.get(TISSERIA, "sub-ada", TENANT, "user-ada")
      .assertLocated("tisseria", TENANT, "user-ada")
      .assertState(MembershipState.ACTIVE)
  }

  @Test
  fun `the last active owner cannot be suspended removed or demoted until another owner exists`() {
    knownRoles("escalia")
    tester.givenIdentity(ProductIdentityMapping("escalia", "sub-ada", "user-ada"))
    tester.givenIdentity(ProductIdentityMapping("escalia", "sub-ben", "user-ben"))

    tester.create(ESCALIA, "sub-ada", TENANT, "user-ada", setOf("OWNER")).assertRoles("OWNER")
    tester.assertSuspendFails(ESCALIA, "sub-ada", TENANT, "user-ada", IamErrorCode.LAST_OWNER_PROTECTED)
    tester.assertRemoveFails(ESCALIA, "sub-ada", TENANT, "user-ada", IamErrorCode.LAST_OWNER_PROTECTED)
    tester.assertReplaceRolesFails(
      ESCALIA,
      "sub-ada",
      TENANT,
      "user-ada",
      setOf("VIEWER"),
      IamErrorCode.LAST_OWNER_PROTECTED,
    )

    tester.create(ESCALIA, "sub-ada", TENANT, "user-ben", setOf("OWNER")).assertRoles("OWNER")
    tester.replaceRoles(ESCALIA, "sub-ada", TENANT, "user-ada", setOf("VIEWER")).assertRoles("VIEWER")
    tester.remove(ESCALIA, "sub-ben", TENANT, "user-ada").assertState(MembershipState.REMOVED)
    tester.assertGetFails(ESCALIA, "sub-ben", TENANT, "user-ada", IamErrorCode.MEMBERSHIP_NOT_FOUND)
    tester.assertProjection("escalia", TENANT, "user-ada", active = false)
    tester.assertProjection("escalia", TENANT, "user-ben", active = true)
    tester.assertSuspendFails(ESCALIA, "sub-ben", TENANT, "user-ben", IamErrorCode.LAST_OWNER_PROTECTED)
  }

  @Test
  fun `an unknown role is rejected and a removed membership stays closed`() {
    knownRoles("escalia")
    tester.givenIdentity(ProductIdentityMapping("escalia", "sub-ada", "user-ada"))
    tester.givenIdentity(ProductIdentityMapping("escalia", "sub-ben", "user-ben"))

    tester.assertCreateFails(
      ESCALIA,
      "sub-ada",
      TENANT,
      "user-ben",
      setOf("OWNER"),
      IamErrorCode.MEMBERSHIP_CONFLICT,
    )
    tester.assertCreateFails(
      ESCALIA,
      "sub-ada",
      TENANT,
      "user-ada",
      setOf("NOPE"),
      IamErrorCode.UNKNOWN_ROLE,
    )
    tester.create(ESCALIA, "sub-ada", TENANT, "user-ada", setOf("OWNER"))
    tester.assertCreateFails(
      ESCALIA,
      "sub-ada",
      TENANT,
      "user-unknown",
      setOf("VIEWER"),
      IamErrorCode.IDENTITY_NOT_FOUND,
    )
    tester.create(ESCALIA, "sub-ada", TENANT, "user-ben", setOf("OWNER"))
    tester.remove(ESCALIA, "sub-ben", TENANT, "user-ada").assertState(MembershipState.REMOVED)
    tester.assertCreateFails(
      ESCALIA,
      "sub-ben",
      TENANT,
      "user-ada",
      setOf("OWNER"),
      IamErrorCode.MEMBERSHIP_CONFLICT,
    )
  }

  @Test
  fun `creating the same membership twice returns the existing record`() {
    knownRoles("escalia")
    tester.givenIdentity(ProductIdentityMapping("escalia", "sub-ada", "user-ada"))

    val created =
      tester.create(ESCALIA, "sub-ada", TENANT, "user-ada", setOf("VIEWER"))
        .assertOrigin(MembershipOrigin.ACCOUNT_OPENING)
        .assertRoles("OWNER", "VIEWER")
    val replay = tester.create(ESCALIA, "sub-ada", TENANT, "user-ada", setOf("VIEWER"))
    replay.assertSameMembership(created).assertRoles("OWNER", "VIEWER")
  }

  @Test
  fun `suspending activating changing roles and removing record an invalidation and the last owner does not`() {
    knownRoles("escalia")
    tester.givenIdentity(ProductIdentityMapping("escalia", "sub-ada", "user-ada"))
    tester.givenIdentity(ProductIdentityMapping("escalia", "sub-ben", "user-ben"))

    tester.create(ESCALIA, "sub-ada", TENANT, "user-ada", setOf("OWNER"))
    tester.assertSuspendFails(ESCALIA, "sub-ada", TENANT, "user-ada", IamErrorCode.LAST_OWNER_PROTECTED)
    tester.assertNoInvalidation("escalia", TENANT, "user-ada")

    tester.create(ESCALIA, "sub-ada", TENANT, "user-ben", setOf("OWNER"))
    tester.suspend(ESCALIA, "sub-ben", TENANT, "user-ada").assertState(MembershipState.SUSPENDED)
    tester.activate(ESCALIA, "sub-ben", TENANT, "user-ada").assertState(MembershipState.ACTIVE)
    tester.replaceRoles(ESCALIA, "sub-ben", TENANT, "user-ada", setOf("VIEWER")).assertRoles("VIEWER")
    tester.remove(ESCALIA, "sub-ben", TENANT, "user-ada").assertState(MembershipState.REMOVED)
    tester.assertInvalidations(
      "escalia",
      TENANT,
      "user-ada",
      listOf("MEMBERSHIP_SUSPENDED", "MEMBERSHIP_ACTIVATED", "MEMBERSHIP_ROLES_CHANGED", "MEMBERSHIP_REMOVED"),
    )
  }

  @Test
  fun `a viewer can read the tenant and cannot change it and a machine token is rejected`() {
    knownRoles("escalia")
    tester.givenIdentity(ProductIdentityMapping("escalia", "sub-ada", "user-ada"))
    tester.givenIdentity(ProductIdentityMapping("escalia", "sub-ben", "user-ben"))

    tester.create(ESCALIA, "sub-ada", TENANT, "user-ada", setOf("OWNER"))
    tester.create(ESCALIA, "sub-ada", TENANT, "user-ben", setOf("VIEWER")).assertRoles("VIEWER")
    tester.list(ESCALIA, "sub-ben", TENANT).hasUsers("user-ada", "user-ben")
    tester.get(ESCALIA, "sub-ben", TENANT, "user-ada")
      .assertLocated("escalia", TENANT, "user-ada")
      .assertRoles("OWNER")
    tester.assertSuspendFails(ESCALIA, "sub-ben", TENANT, "user-ada", IamErrorCode.ACCESS_DENIED)
    tester.assertCreateFails(
      ESCALIA_MACHINE,
      "machine-caller",
      TENANT,
      "user-ada",
      setOf("OWNER"),
      IamErrorCode.INVALID_CLIENT_TYPE,
    )
  }

  private fun knownRoles(productId: String) {
    tester.givenKnownRole(productId, "OWNER", MembershipPermissions.ALL, principal = true)
    tester.givenKnownRole(productId, "VIEWER", setOf(MembershipPermissions.READ))
  }

  companion object {
    private const val ESCALIA = "escalia-human-client-01"
    private const val TISSERIA = "6e2bvc08qgssveafoh8mpgkaqa"
    private const val ESCALIA_MACHINE = "escalia-machine-client-01"
    private const val TENANT = "tenant-north"
  }
}
