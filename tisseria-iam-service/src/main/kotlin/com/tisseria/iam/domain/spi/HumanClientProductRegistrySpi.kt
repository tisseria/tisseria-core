package com.tisseria.iam.domain.spi

/**
 * Registre produit ↔ app client humain Cognito (spec product-registration).
 * Futur : persistance Mongo ; slice actuel : config YAML.
 */
interface HumanClientProductRegistrySpi {

  fun productCodeForHumanClient(clientId: String): String?

  fun registeredHumanClientIds(): Set<String>

  fun humanClientIdForProduct(productCode: String): String?
}