package com.tisseria.iam.infra.secondary.config

import com.tisseria.iam.domain.model.HumanLoginClientConfig
import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi
import com.tisseria.iam.domain.spi.HumanLoginClientRegistrySpi
import com.tisseria.iam.infra.config.CognitoProperties
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component

@Component
class ConfigHumanLoginClientRegistry(
  private val humanClientRegistry: HumanClientProductRegistrySpi,
  private val properties: CognitoProperties,
) : HumanLoginClientRegistrySpi {

  override fun loginClientForProduct(productCode: String): HumanLoginClientConfig? {
    val clientId = humanClientRegistry.humanClientIdForProduct(productCode) ?: return null
    val secret = properties.humanClientSecrets[clientId]?.trim().orEmpty()
    val userPoolId = properties.userPoolId.trim()
    if (secret.isEmpty()) {
      log.warn(
        "iam.local.human_client_secret_missing product={} clientId={} env={}_HUMAN_CLIENT_SECRET",
        productCode.trim().lowercase(),
        clientId,
        productCode.trim().uppercase(),
      )
      return null
    }
    if (userPoolId.isEmpty()) return null
    return HumanLoginClientConfig(
      userPoolId = userPoolId,
      clientId = clientId,
      clientSecret = secret,
    )
  }

  companion object {
    private val log = LoggerFactory.getLogger(ConfigHumanLoginClientRegistry::class.java)
  }
}