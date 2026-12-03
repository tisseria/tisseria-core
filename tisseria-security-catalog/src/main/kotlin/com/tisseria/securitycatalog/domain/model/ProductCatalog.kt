package com.tisseria.securitycatalog.domain.model

data class ProductCatalog(
    val productCode: String,
    val displayName: String?,
    val catalogVersion: String?,
    val schemaVersion: String?,
    val permissions: List<PermissionEntry>,
)