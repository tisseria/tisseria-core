package com.tisseria.iam.domain.model

data class RolePermission(
  val code: String,
  val commercialFeature: String? = null,
  val copiedFromCatalog: Boolean = false,
) {
  fun normalized(): RolePermission =
    copy(
      code = code.trim(),
      commercialFeature = commercialFeature?.trim()?.ifEmpty { null },
    )
}

data class ProductRole(
  val productId: String,
  val code: String,
  val name: String,
  val description: String,
  val permissions: List<RolePermission>,
  val catalogVersion: String,
  val principal: Boolean = false,
) {
  fun normalized(): ProductRole =
    copy(
      productId = productId.trim().lowercase(),
      code = code.trim(),
      name = name.trim(),
      description = description.trim(),
      permissions =
        permissions
          .map { it.normalized() }
          .filter { it.code.isNotEmpty() }
          .distinctBy { it.code },
      catalogVersion = catalogVersion.trim(),
    )
}

data class CatalogPermission(
  val code: String,
  val commercialFeature: String? = null,
)

data class CatalogSnapshot(
  val productId: String,
  val version: String,
  val permissions: List<CatalogPermission>,
)
