package com.tisseria.iam.infra.config

import com.tisseria.iam.application.workflow.GatewayInternalService
import com.tisseria.iam.domain.api.GatewayInternalApi
import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MachineClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MembershipRepositorySpi
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
@EnableConfigurationProperties(GatewayInternalProperties::class)
class GatewayInternalConfig {

  @Bean
  fun gatewayInternalApi(
    humanClientRegistry: HumanClientProductRegistrySpi,
    machineClientRegistry: MachineClientProductRegistrySpi,
    memberships: MembershipRepositorySpi,
    properties: GatewayInternalProperties,
  ): GatewayInternalApi =
    GatewayInternalService(
      humanClientRegistry = humanClientRegistry,
      machineClientRegistry = machineClientRegistry,
      memberships = memberships,
      requiredScope = properties.internalScope,
    )
}
