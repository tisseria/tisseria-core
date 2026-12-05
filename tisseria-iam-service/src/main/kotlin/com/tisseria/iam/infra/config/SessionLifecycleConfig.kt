package com.tisseria.iam.infra.config

import com.tisseria.iam.application.workflow.SessionLifecycleService
import com.tisseria.iam.domain.api.SessionLifecycleApi
import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi
import com.tisseria.iam.domain.spi.HumanLoginClientRegistrySpi
import com.tisseria.iam.domain.spi.IdentityProviderPort
import com.tisseria.iam.domain.spi.MachineClientProductRegistrySpi
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class SessionLifecycleConfig {

  @Bean
  fun sessionLifecycleApi(
    humanClients: HumanClientProductRegistrySpi,
    machineClients: MachineClientProductRegistrySpi,
    loginClients: HumanLoginClientRegistrySpi,
    identities: IdentityProviderPort,
  ): SessionLifecycleApi =
    SessionLifecycleService(
      humanClients = humanClients,
      machineClients = machineClients,
      loginClients = loginClients,
      identities = identities,
    )
}
