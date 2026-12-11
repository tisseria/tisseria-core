package com.tisseria.securitycatalog.infra.converter

import com.tisseria.securitycatalog.domain.api.result.ProductPermissionsResult
import com.tisseria.securitycatalog.generated.model.PermissionAction
import com.tisseria.securitycatalog.generated.model.PermissionEntry as ApiPermissionEntry
import com.tisseria.securitycatalog.generated.model.ProductPermissionsResponse
import com.tisseria.securitycatalog.generated.model.ProductIndexResponse
import org.springframework.stereotype.Component

@Component
class ProductPermissionsOpenApiConverter {

    fun convertIndex(productCodes: List<String>): ProductIndexResponse =
        ProductIndexResponse(productCodes = productCodes)

    fun convert(result: ProductPermissionsResult): ProductPermissionsResponse =
        ProductPermissionsResponse(
            productCode = result.productCode,
            displayName = result.displayName,
            catalogVersion = result.catalogVersion,
            schemaVersion = result.schemaVersion,
            permissions = result.permissions.map { p ->
                ApiPermissionEntry(
                    module = p.module,
                    moduleKey = p.moduleKey,
                    subModule = p.subModule,
                    subModuleKey = p.subModuleKey,
                    code = p.code,
                    label = p.label,
                    action = p.action?.let { runCatching { PermissionAction.valueOf(it) }.getOrNull() },
                    commercialFeature = p.commercialFeature,
                )
            },
        )
}