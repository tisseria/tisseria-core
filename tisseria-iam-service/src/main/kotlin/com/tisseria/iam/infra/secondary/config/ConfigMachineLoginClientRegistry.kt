package com.tisseria.iam.infra.secondary.config

import com.tisseria.iam.domain.model.MachineLoginClientConfig
import com.tisseria.iam.domain.spi.MachineClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MachineLoginClientRegistrySpi
import com.tisseria.iam.infra.config.CognitoProperties
import org.springframework.stereotype.Component

@Component
class ConfigMachineLoginClientRegistry(
  private val machineClientRegistry: MachineClientProductRegistrySpi,
  private val properties: CognitoProperties,
) : MachineLoginClientRegistrySpi {

  override fun loginClientForProduct(productCode: String): MachineLoginClientConfig? {
    val clientId = machineClientRegistry.machineClientIdForProduct(productCode) ?: return null
    val secret = properties.machineClientSecrets[clientId]?.trim().orEmpty()
    if (secret.isEmpty()) return null
    val scope =
      properties.machineClientScopes[clientId]?.trim().orEmpty().ifEmpty {
        properties.defaultMachineScope.trim()
      }
    if (scope.isEmpty()) return null
    return MachineLoginClientConfig(
      clientId = clientId,
      clientSecret = secret,
      scope = scope,
    )
  }
}