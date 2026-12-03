package com.tisseria.iam.infra.secondary.config

import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi
import com.tisseria.iam.infra.config.CognitoProperties
import org.springframework.stereotype.Component

@Component
class ConfigHumanClientProductRegistry(
  properties: CognitoProperties,
) : HumanClientProductRegistrySpi {

  private val clientIdToProduct: Map<String, String> =
    properties.humanClients
      .mapKeys { (clientId, _) -> clientId.trim() }
      .filterKeys { it.isNotEmpty() }

  override fun productCodeForHumanClient(clientId: String): String? =
    clientIdToProduct[clientId.trim()]

  override fun registeredHumanClientIds(): Set<String> = clientIdToProduct.keys

  override fun humanClientIdForProduct(productCode: String): String? {
    val normalized = productCode.trim().lowercase()
    if (normalized.isEmpty()) return null
    return clientIdToProduct.entries.firstOrNull { it.value.trim().lowercase() == normalized }?.key
  }
}