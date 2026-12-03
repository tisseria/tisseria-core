package com.tisseria.securitycatalog.config

import com.tisseria.securitycatalog.tester.integration.ProductCatalogIntegrationTester
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Import

/**
 * Beans nécessaires aux suites IT (testers HTTP). Ajouter ici chaque nouveau `*IntegrationTester`.
 */
@TestConfiguration
@Import(ProductCatalogIntegrationTester::class)
class IntegrationTestAutoConfiguration