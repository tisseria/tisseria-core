package com.tisseria.securitycatalog.domain.spi

import com.tisseria.securitycatalog.domain.model.ProductCatalog

interface ProductCatalogRepositorySpi {
    fun findByProductCode(productCode: String): ProductCatalog?

    fun listProductCodes(): List<String>
}