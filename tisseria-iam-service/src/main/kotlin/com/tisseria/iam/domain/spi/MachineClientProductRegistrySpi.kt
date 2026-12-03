package com.tisseria.iam.domain.spi

interface MachineClientProductRegistrySpi {
  fun productCodeForMachineClient(clientId: String): String?

  fun machineClientIdForProduct(productCode: String): String?

  fun registeredMachineClientIds(): Set<String>
}