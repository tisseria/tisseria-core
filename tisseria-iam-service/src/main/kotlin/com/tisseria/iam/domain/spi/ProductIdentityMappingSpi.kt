package com.tisseria.iam.domain.spi

import com.tisseria.iam.domain.model.ProductIdentityMapping

/** Legacy account-opening index: (productId, subject Cognito) -> membershipId. */
interface ProductIdentityMappingSpi {
  fun findByProductAndSubject(productId: String, subject: String): ProductIdentityMapping?

  fun save(mapping: ProductIdentityMapping)
}