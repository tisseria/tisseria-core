package com.tisseria.iam.domain.api

import com.tisseria.iam.domain.model.ProductRole
import com.tisseria.iam.domain.model.UserTokenClaims

interface ProductRoleApi {
  fun list(caller: UserTokenClaims): List<ProductRole>

  fun get(caller: UserTokenClaims, roleCode: String): ProductRole

  fun create(
    caller: UserTokenClaims,
    code: String,
    name: String,
    description: String,
    permissions: List<String>,
  ): ProductRole

  fun replace(
    caller: UserTokenClaims,
    roleCode: String,
    name: String,
    description: String,
    permissions: List<String>,
  ): ProductRole
}
