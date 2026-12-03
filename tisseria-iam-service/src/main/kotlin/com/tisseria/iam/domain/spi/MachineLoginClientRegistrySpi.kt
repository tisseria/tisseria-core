package com.tisseria.iam.domain.spi

import com.tisseria.iam.domain.model.MachineLoginClientConfig

interface MachineLoginClientRegistrySpi {
  fun loginClientForProduct(productCode: String): MachineLoginClientConfig?
}