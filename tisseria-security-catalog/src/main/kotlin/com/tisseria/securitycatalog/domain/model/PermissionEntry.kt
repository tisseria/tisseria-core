package com.tisseria.securitycatalog.domain.model

data class PermissionEntry(
    val module: String,
    val moduleKey: String?,
    val subModule: String,
    val subModuleKey: String?,
    val code: String,
    val label: String?,
    val action: String?,
    val commercialFeature: String? = null,
)