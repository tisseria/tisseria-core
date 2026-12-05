package com.tisseria.iam.domain.spi

import com.tisseria.iam.domain.model.ProductIdentityMapping

/**
 * Résolution (productId, subject Cognito) -> userId interne Tisseria.
 * Ne suppose jamais sub == userId. Futur : persistance Mongo ; slice actuel : adapter mémoire.
 */
interface ProductIdentityMappingSpi {
  fun findByProductAndSubject(productId: String, subject: String): ProductIdentityMapping?

  fun findByProductAndUserId(productId: String, userId: String): ProductIdentityMapping?

  fun save(mapping: ProductIdentityMapping)
}
