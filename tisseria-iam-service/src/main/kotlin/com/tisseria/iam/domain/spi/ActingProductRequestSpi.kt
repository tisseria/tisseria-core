package com.tisseria.iam.domain.spi

/**
 * Produit demandé par l'appelant pour cette requête.
 * Absent : le produit du jeton Cognito reste celui de la session.
 */
fun interface ActingProductRequestSpi {
  fun requestedProduct(): String?
}
