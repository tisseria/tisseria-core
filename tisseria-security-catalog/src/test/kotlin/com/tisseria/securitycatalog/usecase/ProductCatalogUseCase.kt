package com.tisseria.securitycatalog.usecase

import com.tisseria.securitycatalog.tester.ProductCatalogTester
import com.tisseria.securitycatalog.testutil.fixture.CatalogFixtures
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

abstract class ProductCatalogUseCase {
    protected abstract val tester: ProductCatalogTester

    @BeforeEach
    fun reset() = tester.clear()

    @Test
    fun `CAT-01 GET permissions returns the full escalia ACL published in the catalog fixture`() {
        // GIVEN
        val expectedCatalog = CatalogFixtures.escaliaPermissionsResult()
        val expectedJson = CatalogFixtures.escaliaPermissionsJson()

        // WHEN
        val outcome = tester.getPermissions("escalia")

        // THEN
        outcome
            .assertMatchesExpected(expectedCatalog)
            .assertMatchesJsonDocument(expectedJson)
    }

    @Test
    fun `CAT-02 unknown product code yields PRODUCT_NOT_FOUND domain port`() {
        // GIVEN
        val unknownCode = "UNKNOWN"

        // WHEN / THEN
        tester.assertNotFound(unknownCode)
    }
}