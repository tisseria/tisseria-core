package com.tisseria.iam.infra.config

import com.tisseria.iam.application.workflow.MachineAuthenticationContextService
import com.tisseria.iam.application.workflow.MachineTokenService
import com.tisseria.iam.domain.api.MachineAuthenticationContextApi
import com.tisseria.iam.domain.api.MachineTokenApi
import com.tisseria.iam.domain.spi.CognitoMachineTokenSpi
import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MachineClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MachineLoginClientRegistrySpi
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class MachineAuthenticationConfig {

  @Bean
  fun machineTokenApi(
    loginClientRegistry: MachineLoginClientRegistrySpi,
    cognitoMachineToken: CognitoMachineTokenSpi,
    cognitoProperties: CognitoProperties,
  ): MachineTokenApi =
    MachineTokenService(
      loginClientRegistry = loginClientRegistry,
      cognitoMachineToken = cognitoMachineToken,
      oauthTokenUri = cognitoProperties.oauthTokenUri,
    )

  @Bean
  fun machineAuthenticationContextApi(
    machineClientRegistry: MachineClientProductRegistrySpi,
    humanClientRegistry: HumanClientProductRegistrySpi,
  ): MachineAuthenticationContextApi =
    MachineAuthenticationContextService(
      machineClientRegistry = machineClientRegistry,
      humanClientRegistry = humanClientRegistry,
    )
}