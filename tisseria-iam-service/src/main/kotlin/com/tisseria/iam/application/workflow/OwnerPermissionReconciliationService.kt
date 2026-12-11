package com.tisseria.iam.application.workflow

import com.tisseria.iam.domain.model.CatalogSnapshot
import com.tisseria.iam.domain.model.ProductRole
import com.tisseria.iam.domain.model.RolePermission
import com.tisseria.iam.domain.spi.RoleRepositorySpi

class OwnerPermissionReconciliationService(
  private val snapshots: () -> List<CatalogSnapshot>,
  private val roles: RoleRepositorySpi,
) {
  fun reconcile() {
    snapshots().forEach(::reconcileProduct)
  }

  private fun reconcileProduct(snapshot: CatalogSnapshot) {
    val desired = snapshot.permissions.map { it.code }.filter { it.isNotBlank() }.toSet()
    val existing = roles.find(snapshot.productId, OWNER)
    if (existing == null) {
      roles.save(
        ProductRole(
          productId = snapshot.productId,
          code = OWNER,
          name = OWNER,
          description = "Default product owner",
          permissions = snapshot.permissions
            .filter { it.code in desired }
            .distinctBy { it.code }
            .map { RolePermission(code = it.code, commercialFeature = it.commercialFeature, copiedFromCatalog = true) },
          catalogVersion = snapshot.version,
          principal = true,
        ),
      )
      return
    }
    val kept = existing.permissions.filter { it.code in desired }
    val keptCodes = kept.map { it.code }.toSet()
    val added =
      snapshot.permissions
        .filter { it.code in desired && it.code !in keptCodes }
        .distinctBy { it.code }
        .map { RolePermission(code = it.code, commercialFeature = it.commercialFeature, copiedFromCatalog = true) }
    val next = kept + added
    val unchanged = next.map { it.code }.toSet() == existing.permissions.map { it.code }.toSet()
    if (unchanged) {
      return
    }
    roles.save(existing.copy(permissions = next, principal = existing.principal || true, catalogVersion = existing.catalogVersion.ifBlank { snapshot.version }))
  }

  companion object {
    const val OWNER: String = "OWNER"
  }
}
