package com.tisseria.securitycatalog.infra.primary.rest

import com.tisseria.securitycatalog.domain.api.ProductCatalogApi
import com.tisseria.securitycatalog.domain.api.query.GetProductPermissions
import com.tisseria.securitycatalog.generated.api.ProductCatalogApiDelegate
import com.tisseria.securitycatalog.generated.model.ProductPermissionsResponse
import com.tisseria.securitycatalog.infra.converter.ProductPermissionsOpenApiConverter
import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Service

@Service
class ProductCatalogApiDelegateAdapter(
    private val catalogApi: ProductCatalogApi,
    private val openApiConverter: ProductPermissionsOpenApiConverter,
) : ProductCatalogApiDelegate {

    override fun getProductPermissions(productCode: String): ResponseEntity<ProductPermissionsResponse> =
        ResponseEntity.ok(
            openApiConverter.convert(catalogApi.getPermissions(GetProductPermissions(productCode))),
        )
}