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
    val bootstrap = properties.bootstrapClients.mapNotNull { it.toRegisteredClient() }
    if (!properties.machineAuth.enabled()) {
      if (bootstrap.isNotEmpty()) {
        clientRegistryHolder.replace(bootstrap)
        log.info("gateway.client_registry.bootstrap count={} (machine-auth disabled)", bootstrap.size)
      } else {
        log.debug("gateway.client_registry.refresh_skipped machine-auth disabled")
      }
      return
    }
    try {
      val clients = iamInternalClient.listRegisteredClients()
      clientRegistryHolder.replace(clients)
      log.info("gateway.client_registry.refreshed count={}", clients.size)
    } catch (ex: Exception) {
      log.warn("gateway.client_registry.refresh_failed message={}", ex.message)
      if (bootstrap.isNotEmpty()) {
        clientRegistryHolder.replace(bootstrap)
        log.warn("gateway.client_registry.bootstrap_fallback count={}", bootstrap.size)
      } else {
        clientRegistryHolder.markRefreshFailed(ex.message ?: ex.javaClass.simpleName)
      }
    }
  }

  private fun GatewayProperties.BootstrapClient.toRegisteredClient(): RegisteredClient? {
    val id = clientId.trim()
    val product = productId.trim().lowercase()
    if (id.isEmpty() || product.isEmpty()) {
      return null
    }
    val type =
      when (callerType.trim().uppercase()) {
        "H2M" -> CallerType.H2M
        "M2M" -> CallerType.M2M
        else -> return null
      }
    return RegisteredClient(clientId = id, productId = product, callerType = type)
  }

  companion object {
    private val log = LoggerFactory.getLogger(ClientRegistryRefresher::class.java)
  }
}