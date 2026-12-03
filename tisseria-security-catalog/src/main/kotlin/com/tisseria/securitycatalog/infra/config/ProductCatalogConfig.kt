package com.tisseria.securitycatalog.infra.config

import com.tisseria.securitycatalog.application.workflow.ProductCatalogService
import com.tisseria.securitycatalog.domain.api.ProductCatalogApi
import com.tisseria.securitycatalog.domain.spi.ProductCatalogRepositorySpi
import com.tisseria.securitycatalog.infra.converter.ProductCatalogToPermissionsResultConverter
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class ProductCatalogConfig {

    @Bean
    fun productCatalogApi(
        repository: ProductCatalogRepositorySpi,
        permissionsResultConverter: ProductCatalogToPermissionsResultConverter,
    ): ProductCatalogApi = ProductCatalogService(repository, permissionsResultConverter)
}