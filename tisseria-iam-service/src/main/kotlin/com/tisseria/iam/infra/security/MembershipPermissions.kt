package com.tisseria.iam.infra.security

object MembershipPermissions {
  const val READ = "memberships-read"
  const val CREATE = "memberships-create"
  const val SUSPEND = "memberships-suspend"
  const val ACTIVATE = "memberships-activate"
  const val REMOVE = "memberships-remove"
  const val ROLES_EDIT = "membership-roles-edit"

  val ALL = setOf(READ, CREATE, SUSPEND, ACTIVATE, REMOVE, ROLES_EDIT)
}
