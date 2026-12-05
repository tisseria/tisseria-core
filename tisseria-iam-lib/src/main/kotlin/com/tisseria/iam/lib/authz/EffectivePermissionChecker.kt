package com.tisseria.iam.lib.authz

interface EffectivePermissionChecker {
  fun assertGranted(required: Set<String>, tenantId: String, allowWithoutMembership: Boolean)
}
