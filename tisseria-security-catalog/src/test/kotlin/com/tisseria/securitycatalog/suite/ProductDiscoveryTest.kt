package com.tisseria.securitycatalog.suite

import com.tisseria.securitycatalog.application.workflow.ProductCatalogService
import com.tisseria.securitycatalog.infra.converter.ProductCatalogToPermissionsResultConverter
import com.tisseria.securitycatalog.infra.secondary.inmemory.InMemoryProductCatalogRepository
import com.tisseria.securitycatalog.testutil.fixture.CatalogFixtures
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class ProductDiscoveryTest {
    @Test
    fun `only registered products appear in discovery`() {
        val repository = InMemoryProductCatalogRepository()
        val catalog = ProductCatalogService(repository, ProductCatalogToPermissionsResultConverter())

        assertThat(catalog.listProductCodes()).isEmpty()
        repository.put(CatalogFixtures.escaliaCatalog())

        assertThat(catalog.listProductCodes()).containsExactly("escalia")
    }
}
