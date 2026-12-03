package com.tisseria.iam.infra.secondary.inmemory

import com.tisseria.iam.domain.spi.MachineClientProductRegistrySpi

class InMemoryMachineClientProductRegistry(
  private val clientIdToProduct: Map<String, String>,
) : MachineClientProductRegistrySpi {

  override fun productCodeForMachineClient(clientId: String): String? =
    clientIdToProduct[clientId.trim()]

  override fun machineClientIdForProduct(productCode: String): String? {
    val normalized = productCode.trim()
    return clientIdToProduct.entries.firstOrNull { it.value == normalized }?.key
  }

  override fun registeredMachineClientIds(): Set<String> = clientIdToProduct.keys
}