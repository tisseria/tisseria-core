package com.tisseria.securitycatalog.infra.primary.rest

import com.tisseria.securitycatalog.domain.api.ProductCatalogApi
import com.tisseria.securitycatalog.domain.api.query.GetProductPermissions
import com.tisseria.securitycatalog.generated.api.ProductCatalogApiDelegate
import com.tisseria.securitycatalog.generated.model.ProductIndexResponse
import com.tisseria.securitycatalog.generated.model.ProductPermissionsResponse
import com.tisseria.securitycatalog.infra.converter.ProductPermissionsOpenApiConverter
import org.springframework.http.ResponseEntity
import org.springframework.beans.factory.annotation.Value
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service

@Service
class ProductCatalogApiDelegateAdapter(
    private val catalogApi: ProductCatalogApi,
    private val openApiConverter: ProductPermissionsOpenApiConverter,
    @Value("\${tisseria.security.debug.log-token:false}")
    private val logToken: Boolean,
) : ProductCatalogApiDelegate {

    override fun listProducts(): ResponseEntity<ProductIndexResponse> =
        ResponseEntity.ok(openApiConverter.convertIndex(catalogApi.listProductCodes()))

    override fun getProductPermissions(productCode: String): ResponseEntity<ProductPermissionsResponse> {
        val authentication = SecurityContextHolder.getContext().authentication
        if (authentication is JwtAuthenticationToken) {
            val token = authentication.token
            if (logToken) {
                log.warn("Tisseria JWT received by security catalog: {}", token.tokenValue)
            } else {
                log.info("Tisseria JWT claims received by security catalog: {}", token.claims)
            }
        }
        return ResponseEntity.ok(
            openApiConverter.convert(catalogApi.getPermissions(GetProductPermissions(productCode))),
        )
    }

    private companion object {
        val log = LoggerFactory.getLogger(ProductCatalogApiDelegateAdapter::class.java)
    }
}