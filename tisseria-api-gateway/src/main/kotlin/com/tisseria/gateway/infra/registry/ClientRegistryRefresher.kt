package com.tisseria.gateway.infra.registry

import com.tisseria.gateway.config.GatewayProperties
import com.tisseria.gateway.infra.iam.IamInternalClient
import org.slf4j.LoggerFactory
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.context.event.EventListener
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

@Component
class ClientRegistryRefresher(
  private val properties: GatewayProperties,
  private val iamInternalClient: IamInternalClient,
  private val clientRegistryHolder: ClientRegistryHolder,
) {

  @EventListener(ApplicationReadyEvent::class)
  fun onReady() {
    refreshIfEnabled()
  }

  @Scheduled(fixedDelayString = "\${tisseria.gateway.iam-internal.refresh-interval-millis:120000}")
  fun scheduledRefresh() {
    refreshIfEnabled()
  }

  private fun refreshIfEnabled() {
    if (!properties.machineAuth.enabled()) {
      log.debug("gateway.client_registry.refresh_skipped machine-auth disabled")
      return
    }
    try {
      val clients = iamInternalClient.listRegisteredClients()
      clientRegistryHolder.replace(clients)
      log.info("gateway.client_registry.refreshed count={}", clients.size)
    } catch (ex: Exception) {
      log.warn("gateway.client_registry.refresh_failed message={}", ex.message)
      clientRegistryHolder.markRefreshFailed(ex.message ?: ex.javaClass.simpleName)
    }
  }

  companion object {
    private val log = LoggerFactory.getLogger(ClientRegistryRefresher::class.java)
  }
}