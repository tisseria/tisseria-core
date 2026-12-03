package com.tisseria.securitycatalog.testutil.mapper

import com.tisseria.securitycatalog.domain.api.result.ProductPermissionsResult
import com.tisseria.securitycatalog.domain.model.PermissionEntry
import com.tisseria.securitycatalog.generated.model.ProductPermissionsResponse
import com.tisseria.securitycatalog.generated.model.PermissionEntry as OpenApiPermissionEntry

object CatalogOpenApiTestMapper {

    fun ProductPermissionsResponse.toDomainResult(): ProductPermissionsResult =
        ProductPermissionsResult(
            productCode = productCode,
            displayName = displayName,
            catalogVersion = catalogVersion,
            schemaVersion = schemaVersion,
            permissions = permissions.map { it.toDomainEntry() },
        )

    private fun OpenApiPermissionEntry.toDomainEntry(): PermissionEntry =
        PermissionEntry(
            module = module,
            moduleKey = moduleKey,
            subModule = subModule,
            subModuleKey = subModuleKey,
            code = code,
            label = label,
            action = action?.value,
            commercialFeature = commercialFeature,
        )
}