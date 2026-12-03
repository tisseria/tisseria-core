package com.tisseria.securitycatalog.domain.exception

import com.tisseria.securitycatalog.domain.model.ProductCatalog

object CatalogExceptions {
    fun productNotFound(productCode: String): CatalogException =
        CatalogException(CatalogErrorCode.PRODUCT_NOT_FOUND, productCode)

    fun invalidProductCode(productCode: String): CatalogException =
        CatalogException(CatalogErrorCode.INVALID_PRODUCT_CODE, productCode)
}

fun ProductCatalog?.orNotFound(productCode: String): ProductCatalog =
    this ?: throw CatalogExceptions.productNotFound(productCode)