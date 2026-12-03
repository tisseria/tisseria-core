package com.tisseria.securitycatalog.infra.converter

import com.tisseria.securitycatalog.domain.api.result.ProductPermissionsResult
import com.tisseria.securitycatalog.domain.model.ProductCatalog
import org.springframework.stereotype.Component

@Component
class ProductCatalogToPermissionsResultConverter {

    fun convert(catalog: ProductCatalog): ProductPermissionsResult =
        ProductPermissionsResult(
            productCode = catalog.productCode,
            displayName = catalog.displayName,
            catalogVersion = catalog.catalogVersion,
            schemaVersion = catalog.schemaVersion,
            permissions = catalog.permissions,
        )
}