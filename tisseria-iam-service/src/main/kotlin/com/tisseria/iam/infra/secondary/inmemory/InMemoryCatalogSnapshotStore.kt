package com.tisseria.iam.infra.secondary.inmemory

import com.tisseria.iam.domain.model.CatalogSnapshot
import com.tisseria.iam.domain.spi.CatalogSnapshotSpi
import java.util.concurrent.ConcurrentHashMap

class InMemoryCatalogSnapshotStore : CatalogSnapshotSpi {
  private val snapshots = ConcurrentHashMap<String, CatalogSnapshot>()

  override fun find(productId: String): CatalogSnapshot? = snapshots[productId.trim().lowercase()]

  fun put(snapshot: CatalogSnapshot) {
    snapshots[snapshot.productId.trim().lowercase()] = snapshot.copy(productId = snapshot.productId.trim().lowercase())
  }

  fun clear() {
    snapshots.clear()
  }
}
