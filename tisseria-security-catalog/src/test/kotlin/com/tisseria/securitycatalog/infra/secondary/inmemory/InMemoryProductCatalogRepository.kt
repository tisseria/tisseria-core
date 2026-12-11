package com.tisseria.securitycatalog.infra.secondary.inmemory

import com.tisseria.securitycatalog.domain.model.ProductCatalog
import com.tisseria.securitycatalog.domain.spi.ProductCatalogRepositorySpi

class InMemoryProductCatalogRepository : ProductCatalogRepositorySpi {
    private val store = mutableMapOf<String, ProductCatalog>()

    fun put(catalog: ProductCatalog) {
        store[catalog.productCode.lowercase()] = catalog
    }

    override fun findByProductCode(productCode: String): ProductCatalog? =
        store[productCode.lowercase()]

    override fun listProductCodes(): List<String> = store.keys.sorted()

    fun clear() = store.clear()
}