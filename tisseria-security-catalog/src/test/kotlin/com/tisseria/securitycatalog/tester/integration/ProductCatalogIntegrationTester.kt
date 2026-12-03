package com.tisseria.securitycatalog.tester.integration

import com.tisseria.securitycatalog.generated.model.ProductPermissionsResponse
import com.tisseria.securitycatalog.tester.ProductCatalogTester
import com.tisseria.securitycatalog.testutil.assertion.CatalogHttpAssertions.expectPermissionsHttpContract
import com.tisseria.securitycatalog.testutil.assertion.CatalogHttpAssertions.expectProductNotFoundHttpBody
import com.tisseria.securitycatalog.testutil.assertion.CatalogHttpAssertions.getProductPermissions
import com.tisseria.securitycatalog.testutil.fixture.CatalogFixtures
import com.tisseria.securitycatalog.testutil.fluent.ProductCatalogTesterResult
import com.tisseria.securitycatalog.testutil.mapper.CatalogOpenApiTestMapper.toDomainResult
import org.springframework.stereotype.Component
import org.springframework.test.web.servlet.MockMvc
import tools.jackson.databind.ObjectMapper

/**
 * IT : mêmes actions que [com.tisseria.securitycatalog.tester.unit.ProductCatalogUnitTester],
 * mais via HTTP (contrat OpenAPI + corps JSON).
 */
@Component
class ProductCatalogIntegrationTester(
    private val mockMvc: MockMvc,
    private val objectMapper: ObjectMapper,
) : ProductCatalogTester {

    override fun clear() = Unit

    override fun getPermissions(productCode: String): ProductCatalogTesterResult {
        val normalized = productCode.trim().lowercase()
        val expectedJson = CatalogFixtures.permissionsJsonFor(normalized)
        var exchange = mockMvc.getProductPermissions(normalized)
        exchange = if (expectedJson != null) {
            exchange.expectPermissionsHttpContract(expectedJson)
        } else {
            exchange.andExpect { status { isOk() } }
        }
        val body = exchange.andReturn().response.contentAsString
        val openApi = objectMapper.readValue(body, ProductPermissionsResponse::class.java)
        return ProductCatalogTesterResult(openApi.toDomainResult())
    }

    override fun assertNotFound(productCode: String) {
        val normalized = productCode.trim().lowercase()
        mockMvc.getProductPermissions(normalized)
            .expectProductNotFoundHttpBody(CatalogFixtures.productNotFoundJson(normalized))
            .andReturn()
    }
}