package com.tisseria.iam.domain.spi

import com.tisseria.iam.domain.api.ProductGrant
import com.tisseria.iam.domain.api.ProductGrantKey

data class StoredProductGrant(val grant: ProductGrant, val revision: Long)

interface ProductGrantStore {
  fun find(key: ProductGrantKey): StoredProductGrant?
  fun replace(key: ProductGrantKey, expectedRevision: Long?, grant: ProductGrant): Boolean
}
