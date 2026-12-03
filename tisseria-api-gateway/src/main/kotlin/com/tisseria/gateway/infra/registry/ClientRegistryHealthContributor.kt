package com.tisseria.gateway.infra.registry

import com.tisseria.gateway.config.GatewayProperties
import org.springframework.boot.health.contributor.Health
import org.springframework.boot.health.contributor.HealthIndicator
import org.springframework.stereotype.Component

@Component("clientRegistry")
class ClientRegistryHealthContributor(
  private val properties: GatewayProperties,
  private val clientRegistryHolder: ClientRegistryHolder,
) : HealthIndicator {

  override fun health(): Health {
    if (!properties.machineAuth.enabled()) {
      return Health.up().withDetail("clientRegistry", "machine-auth-disabled").build()
    }
    val error = clientRegistryHolder.lastRefreshError()
    val count = clientRegistryHolder.allClients().size
    val refreshedAt = clientRegistryHolder.refreshedAt()
    if (error != null && count == 0) {
      return Health.down().withDetail("lastError", error).build()
    }
    var builder = Health.up().withDetail("clientCount", count)
    if (refreshedAt != null) {
      builder = builder.withDetail("refreshedAt", refreshedAt.toString())
    }
    if (error != null) {
      builder = builder.withDetail("lastError", error)
    }
    return builder.build()
  }
}