package com.tisseria.iam.infra.config

import com.tisseria.iam.application.workflow.AccountAccessGuard
import com.tisseria.iam.application.workflow.AuthenticationContextService
import com.tisseria.iam.application.workflow.HumanActingProduct
import com.tisseria.iam.domain.api.AuthenticationContextApi
import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MachineClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MembershipRepositorySpi
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class AuthenticationContextConfig {

  @Bean
  fun authenticationContextApi(
    humanClientRegistry: HumanClientProductRegistrySpi,
    machineClientRegistry: MachineClientProductRegistrySpi,
    accessGuard: AccountAccessGuard,
    memberships: MembershipRepositorySpi,
    actingProduct: HumanActingProduct,
  ): AuthenticationContextApi =
    AuthenticationContextService(
      humanClientRegistry = humanClientRegistry,
      machineClientRegistry = machineClientRegistry,
      accessGuard = accessGuard,
      memberships = memberships,
      actingProduct = actingProduct,
    )
}