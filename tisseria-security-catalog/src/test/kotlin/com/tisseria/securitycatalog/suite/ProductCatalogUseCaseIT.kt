package com.tisseria.securitycatalog.suite

import com.tisseria.securitycatalog.tester.ProductCatalogTester
import com.tisseria.securitycatalog.tester.integration.ProductCatalogIntegrationTester
import com.tisseria.securitycatalog.testutil.annotation.IntegrationTest
import com.tisseria.securitycatalog.usecase.ProductCatalogUseCase
import org.springframework.beans.factory.annotation.Autowired

@IntegrationTest
class ProductCatalogUseCaseIT : ProductCatalogUseCase() {

    @Autowired
    private lateinit var integrationTester: ProductCatalogIntegrationTester

    override val tester: ProductCatalogTester
        get() = integrationTester
}