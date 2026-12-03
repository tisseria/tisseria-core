package com.tisseria.iam.infra.config

import com.tisseria.iam.application.workflow.AccountAccessGuard
import com.tisseria.iam.application.workflow.AuthenticationContextService
import com.tisseria.iam.domain.api.AuthenticationContextApi
import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MachineClientProductRegistrySpi
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class AuthenticationContextConfig {

  @Bean
  fun authenticationContextApi(
    humanClientRegistry: HumanClientProductRegistrySpi,
    machineClientRegistry: MachineClientProductRegistrySpi,
    accessGuard: AccountAccessGuard,
  ): AuthenticationContextApi =
    AuthenticationContextService(
      humanClientRegistry = humanClientRegistry,
      machineClientRegistry = machineClientRegistry,
      accessGuard = accessGuard,
    )
}