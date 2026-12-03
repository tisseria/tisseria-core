package com.tisseria.iam.infra.secondary.config

import com.tisseria.iam.domain.spi.MachineClientProductRegistrySpi
import com.tisseria.iam.infra.config.CognitoProperties
import org.springframework.stereotype.Component

@Component
class ConfigMachineClientProductRegistry(
  properties: CognitoProperties,
) : MachineClientProductRegistrySpi {

  private val clientIdToProduct: Map<String, String> =
    properties.machineClients
      .mapKeys { (clientId, _) -> clientId.trim() }
      .filterKeys { it.isNotEmpty() }

  override fun productCodeForMachineClient(clientId: String): String? =
    clientIdToProduct[clientId.trim()]

  override fun machineClientIdForProduct(productCode: String): String? {
    val normalized = productCode.trim()
    if (normalized.isEmpty()) return null
    return clientIdToProduct.entries.firstOrNull { it.value == normalized }?.key
  }

  override fun registeredMachineClientIds(): Set<String> = clientIdToProduct.keys
}