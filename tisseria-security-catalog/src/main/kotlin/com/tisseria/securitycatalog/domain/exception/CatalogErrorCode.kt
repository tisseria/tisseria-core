package com.tisseria.securitycatalog.domain.exception

enum class CatalogErrorCode(
    val code: String,
    val kind: CatalogErrorKind,
    private val messageTemplate: (Array<out Any?>) -> String,
) {
    PRODUCT_NOT_FOUND(
        code = "PRODUCT_NOT_FOUND",
        kind = CatalogErrorKind.NOT_FOUND,
        messageTemplate = { args -> "Produit ${args.firstOrNull() ?: "?"} inconnu" },
    ),
    INVALID_PRODUCT_CODE(
        code = "INVALID_PRODUCT_CODE",
        kind = CatalogErrorKind.BAD_REQUEST,
        messageTemplate = { args -> "Code produit invalide: ${args.firstOrNull()}" },
    ),
    ;

    fun message(vararg args: Any?): String = messageTemplate(args)
}