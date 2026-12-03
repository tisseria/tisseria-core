package com.tisseria.gateway.infra.host

import com.tisseria.gateway.config.GatewayProperties
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class TrustedHostProductResolverTest {

  private val resolver =
    TrustedHostProductResolver(
      GatewayProperties(
        hostRouting =
          GatewayProperties.HostRouting(
            baseDomain = "api.tisseria.com",
            defaultProductId = "tisseria",
          ),
      ),
    )

  @Test
  fun `resolves host without port`() {
    assertThat(resolver.resolve("escalia.api.tisseria.com")).isEqualTo("escalia")
    assertThat(resolver.resolve("escalia.api.tisseria.com:8080")).isEqualTo("escalia")
  }

  @Test
  fun `unknown host returns null`() {
    assertThat(resolver.resolve("unknown.example.com")).isNull()
  }
}