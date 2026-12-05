package com.tisseria.iam.domain.spi

import com.tisseria.iam.domain.model.CatalogSnapshot

interface CatalogSnapshotSpi {
  fun find(productId: String): CatalogSnapshot?
}
