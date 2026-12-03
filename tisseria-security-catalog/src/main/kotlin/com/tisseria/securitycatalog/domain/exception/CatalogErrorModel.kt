package com.tisseria.securitycatalog.domain.exception

data class CatalogErrorModel(
    val code: CatalogErrorCode,
    val message: String,
) {
    val codeValue: String get() = code.code
    val kind: CatalogErrorKind get() = code.kind
}