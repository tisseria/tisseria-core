package com.tisseria.securitycatalog.testutil.annotation

import com.tisseria.securitycatalog.SecurityCatalogApplication
import com.tisseria.securitycatalog.config.IntegrationTestAutoConfiguration
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import kotlin.annotation.AnnotationRetention.RUNTIME
import kotlin.annotation.AnnotationTarget.CLASS

/**
 * Suite IT FluentCaseTest : contexte Spring complet + MockMvc + testers d'intégration.
 * Ne pas dupliquer `@SpringBootTest` / `@AutoConfigureMockMvc` sur les classes `*UseCaseIT`.
 */
@Target(CLASS)
@Retention(RUNTIME)
@SpringBootTest(classes = [SecurityCatalogApplication::class, IntegrationTestAutoConfiguration::class])
@AutoConfigureMockMvc(addFilters = false)
annotation class IntegrationTest