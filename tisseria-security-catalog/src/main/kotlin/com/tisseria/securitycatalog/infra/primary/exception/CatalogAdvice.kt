package com.tisseria.securitycatalog.infra.primary.exception

import com.tisseria.securitycatalog.domain.exception.CatalogException
import com.tisseria.securitycatalog.generated.model.CatalogError
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

@RestControllerAdvice
class CatalogAdvice {

    @ExceptionHandler(CatalogException::class)
    fun handleCatalogException(ex: CatalogException): ResponseEntity<CatalogError> {
        val status = CatalogHttpStatusMapper.toHttpStatus(ex.kind)
        val body = CatalogError(
            code = ex.code,
            message = ex.message,
        )
        return ResponseEntity.status(status).body(body)
    }
}