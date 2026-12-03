package com.tisseria.securitycatalog.infra.primary.exception

import com.tisseria.securitycatalog.domain.exception.CatalogErrorKind
import org.springframework.http.HttpStatus

object CatalogHttpStatusMapper {
    fun toHttpStatus(kind: CatalogErrorKind): HttpStatus = when (kind) {
        CatalogErrorKind.NOT_FOUND -> HttpStatus.NOT_FOUND
        CatalogErrorKind.BAD_REQUEST -> HttpStatus.BAD_REQUEST
    }
}