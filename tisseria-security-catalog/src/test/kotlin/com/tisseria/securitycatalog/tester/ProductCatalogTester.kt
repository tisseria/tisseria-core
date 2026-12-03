package com.tisseria.securitycatalog.tester

import com.tisseria.securitycatalog.domain.exception.CatalogErrorCode
import com.tisseria.securitycatalog.domain.exception.CatalogException
import com.tisseria.securitycatalog.testutil.fluent.ProductCatalogTesterResult

interface ProductCatalogTester {
    fun clear()
    fun getPermissions(productCode: String): ProductCatalogTesterResult
    fun assertNotFound(productCode: String) {
        try {
            getPermissions(productCode)
        } catch (e: CatalogException) {
            check(e.code == CatalogErrorCode.PRODUCT_NOT_FOUND.code)
            return
        }
        error("Expected PRODUCT_NOT_FOUND for $productCode")
    }
}