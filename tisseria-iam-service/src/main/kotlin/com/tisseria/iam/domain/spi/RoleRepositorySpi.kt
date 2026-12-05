package com.tisseria.iam.domain.spi

import com.tisseria.iam.domain.model.ProductRole

interface RoleRepositorySpi : ProductRoleCatalogSpi, RolePermissionResolverSpi {
  fun find(productId: String, code: String): ProductRole?

  fun list(productId: String): List<ProductRole>

  fun save(role: ProductRole)
}
