package com.tisseria.securitycatalog.infra.converter

import com.tisseria.securitycatalog.domain.model.PermissionEntry
import com.tisseria.securitycatalog.domain.model.ProductCatalog
import com.tisseria.securitycatalog.domain.model.acl.ProductAclFileModel
import org.springframework.stereotype.Component

@Component
class AclFileToProductCatalogConverter {

    fun convertFile(file: ProductAclFileModel): ProductCatalog {
        val permissions = file.modules.flatMap { module ->
            module.subModules.flatMap { sub ->
                sub.permissions.map { code ->
                    PermissionEntry(
                        module = module.module,
                        moduleKey = module.module,
                        subModule = sub.name,
                        subModuleKey = sub.id,
                        code = code,
                        label = humanLabel(code),
                        action = inferAction(code),
                        commercialFeature = file.commercialBindings[code],
                    )
                }
            }
        }
        return ProductCatalog(
            productCode = file.productCode.lowercase(),
            displayName = file.displayName,
            catalogVersion = file.catalogVersion,
            schemaVersion = file.schemaVersion,
            permissions = permissions,
        )
    }

    private fun humanLabel(code: String): String =
        code.replace('-', ' ').replaceFirstChar { it.titlecase() }

    private fun inferAction(code: String): String? = when {
        code.endsWith("-read") || code.endsWith("-view") || code.endsWith("-list") -> "READ"
        code.endsWith("-create") -> "WRITE"
        code.endsWith("-edit") || code.endsWith("-suspend") || code.endsWith("-activate") -> "WRITE"
        code.endsWith("-delete") || code.endsWith("-remove") -> "DELETE"
        code.endsWith("-execute") -> "EXECUTE"
        code.endsWith("-export") -> "EXPORT"
        code.endsWith("-manage") -> "ADMIN"
        else -> null
    }
}