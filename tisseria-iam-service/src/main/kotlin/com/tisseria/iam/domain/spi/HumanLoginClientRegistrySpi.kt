package com.tisseria.iam.domain.spi

import com.tisseria.iam.domain.model.HumanLoginClientConfig

interface HumanLoginClientRegistrySpi {
  fun loginClientForProduct(productCode: String): HumanLoginClientConfig?
}