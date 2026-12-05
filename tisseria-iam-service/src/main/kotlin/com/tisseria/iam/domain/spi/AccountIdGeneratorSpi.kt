package com.tisseria.iam.domain.spi

interface AccountIdGeneratorSpi {
  fun nextUserId(): String

  fun nextTenantId(): String
}
