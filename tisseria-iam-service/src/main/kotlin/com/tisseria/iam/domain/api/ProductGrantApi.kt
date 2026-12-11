package com.tisseria.iam.domain.api

import com.tisseria.iam.domain.model.UserTokenClaims

data class ProductGrantKey(val sourceProductId: String, val subject: String, val targetProductId: String)

data class ProductGrant(val productGlobal: Boolean = false, val tenantIds: Set<String> = emptySet()) {
  fun allows(tenantId: String?): Boolean = productGlobal || (tenantId != null && tenantId in tenantIds)
}

interface ProductGrantApi {
  fun get(caller: UserTokenClaims, key: ProductGrantKey): ProductGrant
  fun replace(caller: UserTokenClaims, key: ProductGrantKey, grant: ProductGrant): ProductGrant
  fun allows(caller: UserTokenClaims, targetProductId: String, tenantId: String?): Boolean

  /** Fails closed when the caller cannot administer the current grant row (same rules as get). */
  fun assertAdministrationScope(caller: UserTokenClaims, key: ProductGrantKey)
}
