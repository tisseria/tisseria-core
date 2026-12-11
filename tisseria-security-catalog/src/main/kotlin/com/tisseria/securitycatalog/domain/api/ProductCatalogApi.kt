package com.tisseria.securitycatalog.domain.api

import com.tisseria.securitycatalog.domain.api.query.GetProductPermissions
import com.tisseria.securitycatalog.domain.api.result.ProductPermissionsResult

interface ProductCatalogApi {
    fun listProductCodes(): List<String>
    fun getPermissions(query: GetProductPermissions): ProductPermissionsResult
}