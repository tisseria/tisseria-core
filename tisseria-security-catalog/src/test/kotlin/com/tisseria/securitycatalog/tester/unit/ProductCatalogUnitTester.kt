package com.tisseria.securitycatalog.tester.unit

import com.tisseria.securitycatalog.application.workflow.ProductCatalogService
import com.tisseria.securitycatalog.domain.api.query.GetProductPermissions
import com.tisseria.securitycatalog.infra.converter.ProductCatalogToPermissionsResultConverter
import com.tisseria.securitycatalog.infra.secondary.inmemory.InMemoryProductCatalogRepository
import com.tisseria.securitycatalog.tester.ProductCatalogTester
import com.tisseria.securitycatalog.testutil.fluent.ProductCatalogTesterResult
import com.tisseria.securitycatalog.testutil.fixture.CatalogFixtures

class ProductCatalogUnitTester : ProductCatalogTester {
    private val repository = InMemoryProductCatalogRepository()
    private val api = ProductCatalogService(
        repository,
        ProductCatalogToPermissionsResultConverter(),
    )

    override fun clear() {
        repository.clear()
        repository.put(CatalogFixtures.escaliaCatalog())
    }

    init {
        clear()
    }

    override fun getPermissions(productCode: String): ProductCatalogTesterResult =
        ProductCatalogTesterResult(api.getPermissions(GetProductPermissions(productCode)))
}