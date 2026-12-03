package com.tisseria.securitycatalog.domain.model.acl

/**
 * Forme YAML alignée sur multiflex `acl_models.yml` (module → subModules → permissions).
 */
data class AclModuleModel(
    val module: String,
    val subModules: List<AclSubModuleModel> = emptyList(),
)

data class AclSubModuleModel(
    val id: String,
    val name: String,
    val permissions: List<String> = emptyList(),
)