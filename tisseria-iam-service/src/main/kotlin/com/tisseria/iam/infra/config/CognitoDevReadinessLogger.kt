package com.tisseria.iam.infra.config

import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi
import org.slf4j.LoggerFactory
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.context.event.EventListener
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Component

@Component
@Profile("dev")
class CognitoDevReadinessLogger(
  private val cognitoProperties: CognitoProperties,
  private val humanClientRegistry: HumanClientProductRegistrySpi,
) {

  @EventListener(ApplicationReadyEvent::class)
  fun logHumanLoginReadiness() {
    val products =
      cognitoProperties.humanClients.values.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct()
    if (products.isEmpty()) {
      log.warn("iam.dev.no_human_products — lancer avec spring.profiles.active=dev et human-clients dans application-dev.yml")
      return
    }
    for (clientId in humanClientRegistry.registeredHumanClientIds()) {
      val product = cognitoProperties.humanClients[clientId]?.trim().orEmpty()
      val secret = cognitoProperties.humanClientSecrets[clientId]?.trim().orEmpty()
      if (secret.isEmpty()) {
        log.warn(
          "iam.dev.human_login_not_ready product={} clientId={} — définir TISSERIA_COGNITO_TISSERIA_HUMAN_CLIENT_SECRET",
          product,
          clientId,
        )
      } else {
        log.info("iam.dev.human_login_ready product={} clientId={}", product, clientId)
      }
    }
  }

  companion object {
    private val log = LoggerFactory.getLogger(CognitoDevReadinessLogger::class.java)
  }
}