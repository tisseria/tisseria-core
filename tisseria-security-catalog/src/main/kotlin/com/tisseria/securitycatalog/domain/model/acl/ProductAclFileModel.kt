package com.tisseria.securitycatalog.domain.model.acl

data class ProductAclFileModel(
    val productCode: String,
    val displayName: String? = null,
    val catalogVersion: String? = null,
    val schemaVersion: String? = null,
    val commercialBindings: Map<String, String> = emptyMap(),
    val modules: List<AclModuleModel> = emptyList(),
)