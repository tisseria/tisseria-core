package com.tisseria.iam.domain.spi

interface ProductRoleCatalogSpi {
  fun knowsRole(productId: String, role: String): Boolean

  fun principalRole(productId: String): String?
}
