package com.tisseria.gateway.config

import com.github.benmanes.caffeine.cache.Cache
import com.github.benmanes.caffeine.cache.Caffeine
import com.tisseria.gateway.infra.registry.ResolvedIdentity
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
@EnableConfigurationProperties(GatewayProperties::class)
class GatewayCacheConfig {

  @Bean
  fun identityCache(properties: GatewayProperties): Cache<String, ResolvedIdentity> =
    Caffeine.newBuilder()
      .expireAfterWrite(properties.caches.identityTtl)
      .maximumSize(properties.caches.identityMaximumSize)
      .build()
}