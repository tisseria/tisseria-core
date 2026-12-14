package com.tisseria.iam.testutil

import com.tisseria.securitycatalog.permissions.TisseriaPermissions

object MembershipPermissionFixtures {
  val ALL = setOf(
    TisseriaPermissions.MEMBERSHIPS_READ,
    TisseriaPermissions.MEMBERSHIPS_CREATE,
    TisseriaPermissions.MEMBERSHIPS_SUSPEND,
    TisseriaPermissions.MEMBERSHIPS_ACTIVATE,
    TisseriaPermissions.MEMBERSHIPS_REMOVE,
    TisseriaPermissions.MEMBERSHIP_ROLES_EDIT,
  )
}
