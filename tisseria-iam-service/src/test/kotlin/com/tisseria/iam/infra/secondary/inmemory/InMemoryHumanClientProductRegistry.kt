package com.tisseria.iam.infra.secondary.inmemory

import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi

class InMemoryHumanClientProductRegistry(
  private val clientIdToProduct: Map<String, String>,
) : HumanClientProductRegistrySpi {

  override fun productCodeForHumanClient(clientId: String): String? =
    clientIdToProduct[clientId.trim()]

  override fun registeredHumanClientIds(): Set<String> = clientIdToProduct.keys

  override fun humanClientIdForProduct(productCode: String): String? {
    val normalized = productCode.trim()
    return clientIdToProduct.entries.firstOrNull { it.value == normalized }?.key
  }
}