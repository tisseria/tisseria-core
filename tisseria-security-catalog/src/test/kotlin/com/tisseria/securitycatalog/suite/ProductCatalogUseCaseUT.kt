package com.tisseria.securitycatalog.suite

import com.tisseria.securitycatalog.tester.ProductCatalogTester
import com.tisseria.securitycatalog.tester.unit.ProductCatalogUnitTester
import com.tisseria.securitycatalog.usecase.ProductCatalogUseCase

class ProductCatalogUseCaseUT : ProductCatalogUseCase() {
    override val tester: ProductCatalogTester = ProductCatalogUnitTester()
}