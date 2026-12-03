package com.tisseria.securitycatalog.domain.exception

class CatalogException(
    val error: CatalogErrorModel,
) : RuntimeException(error.message) {

    val code: String get() = error.codeValue
    val kind: CatalogErrorKind get() = error.kind

    constructor(errorCode: CatalogErrorCode, vararg args: Any?) : this(
        error = CatalogErrorModel(
            code = errorCode,
            message = errorCode.message(*args),
        ),
    )
}