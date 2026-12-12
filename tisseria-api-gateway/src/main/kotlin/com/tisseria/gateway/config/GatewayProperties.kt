package com.tisseria.gateway.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties("tisseria.gateway")
data class GatewayProperties(
  val services: Services = Services(),
  val caches: Caches = Caches(),
  val iamInternal: IamInternal = IamInternal(),
  val hostRouting: HostRouting = HostRouting(),
  val machineAuth: MachineAuth = MachineAuth(),
  val revocation: Revocation = Revocation(),
  val accessContext: AccessContext = AccessContext(),
  val bootstrapClients: List<BootstrapClient> = emptyList(),
) {
  data class Services(
    val iam: String = "http://localhost:8081",
    val products: Map<String, String> = emptyMap(),
  )

  data class Caches(
    val clientRegistryTtl: java.time.Duration = java.time.Duration.ofMinutes(5),
    val identityTtl: java.time.Duration = java.time.Duration.ofMinutes(5),
    val identityMaximumSize: Long = 10_000,
  )

  data class IamInternal(
    val refreshIntervalMillis: Long = 120_000,
    val requiredScope: String = "tisseria-iam/gateway-internal",
  )

  data class HostRouting(
    val baseDomain: String = "api.tisseria.com",
    val defaultProductId: String = "tisseria",
  )

  data class MachineAuth(
    val tokenUri: String = "",
    val clientId: String = "",
    val clientSecret: String = "",
    val scope: String = "tisseria-iam/gateway-internal",
  ) {
    fun enabled(): Boolean =
      tokenUri.isNotBlank() && clientId.isNotBlank() && clientSecret.isNotBlank()
  }

  data class Revocation(
    val enabled: Boolean = true,
    val failClosed: Boolean = true,
  )

  data class AccessContext(
    val invalidation: Invalidation = Invalidation(),
  )

  data class Invalidation(
    val enabled: Boolean = false,
    val bootstrapServers: String = "",
    val topic: String = "tisseria.local.iam.escalia.events",
    val groupId: String = "tisseria-gateway-access-context",
  )

  data class BootstrapClient(
    val clientId: String = "",
    val productId: String = "",
    val callerType: String = "H2M",
  )
}