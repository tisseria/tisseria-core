package com.tisseria.iam.domain.spi

import com.tisseria.iam.domain.model.ProvisionedAccount

interface AccountReferenceStoreSpi {
  fun find(productId: String, consumerReference: String): ProvisionedAccount?

  fun occupiesTenant(productId: String, tenantId: String): Boolean

  fun save(account: ProvisionedAccount)
}
