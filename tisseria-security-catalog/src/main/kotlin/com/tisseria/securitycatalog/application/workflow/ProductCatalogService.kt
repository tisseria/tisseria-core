package com.tisseria.securitycatalog.application.workflow

import com.tisseria.securitycatalog.domain.api.ProductCatalogApi
import com.tisseria.securitycatalog.domain.api.query.GetProductPermissions
import com.tisseria.securitycatalog.domain.api.result.ProductPermissionsResult
import com.tisseria.securitycatalog.domain.exception.orNotFound
import com.tisseria.securitycatalog.domain.spi.ProductCatalogRepositorySpi
import com.tisseria.securitycatalog.infra.converter.ProductCatalogToPermissionsResultConverter

class ProductCatalogService(
    private val repository: ProductCatalogRepositorySpi,
    private val permissionsResultConverter: ProductCatalogToPermissionsResultConverter,
) : ProductCatalogApi {
    override fun listProductCodes(): List<String> = repository.listProductCodes().distinct().sorted()

    override fun getPermissions(query: GetProductPermissions): ProductPermissionsResult {
        val normalized = query.productCode.trim().lowercase()
        val catalog = repository.findByProductCode(normalized).orNotFound(normalized)
        return permissionsResultConverter.convert(catalog)
    }
}