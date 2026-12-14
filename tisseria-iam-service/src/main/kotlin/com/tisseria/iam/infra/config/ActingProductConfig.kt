package com.tisseria.iam.infra.config

import com.tisseria.iam.application.workflow.HumanActingProduct
import com.tisseria.iam.domain.spi.ActingProductRequestSpi
import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MachineClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MembershipRepositorySpi
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class ActingProductConfig {
  @Bean
  fun humanActingProduct(
    humanClients: HumanClientProductRegistrySpi,
    machineClients: MachineClientProductRegistrySpi,
    memberships: MembershipRepositorySpi,
    request: ActingProductRequestSpi,
  ): HumanActingProduct = HumanActingProduct(humanClients, machineClients, memberships, request)
}
