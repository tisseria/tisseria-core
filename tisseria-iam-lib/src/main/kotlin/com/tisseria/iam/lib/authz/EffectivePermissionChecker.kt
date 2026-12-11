package com.tisseria.iam.lib.authz

import org.springframework.security.access.AccessDeniedException

interface EffectivePermissionChecker {
  fun assertGranted(required: Set<String>, tenantId: String, allowWithoutMembership: Boolean, match: PermissionMatch)

  fun assertGrantedForProduct(required: Set<String>, tenantId: String, productId: String, match: PermissionMatch) {
    throw AccessDeniedException("Explicit product authorization is not supported")
  }

  fun assertGrantAdministration(
    required: Set<String>,
    match: PermissionMatch,
    sourceProductId: String,
    subject: String,
    targetProductId: String,
  ) {
    throw AccessDeniedException("Grant administration is not supported")
  }

  fun assertProductEligible(tenantId: String?, productId: String) {
    throw AccessDeniedException("Product eligibility is not supported")
  }
}

enum class PermissionMatch { ALL, ANY }
