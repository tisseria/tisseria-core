package com.tisseria.securitycatalog.domain.api.result

import com.tisseria.securitycatalog.domain.model.PermissionEntry

data class ProductPermissionsResult(
    val productCode: String,
    val displayName: String?,
    val catalogVersion: String?,
    val schemaVersion: String?,
    val permissions: List<PermissionEntry>,
)