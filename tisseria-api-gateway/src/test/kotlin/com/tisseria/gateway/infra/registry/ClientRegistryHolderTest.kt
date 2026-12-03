package com.tisseria.gateway.infra.registry

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class ClientRegistryHolderTest {

  @Test
  fun `replace indexes clients by id`() {
    val holder = ClientRegistryHolder()
    holder.replace(
      listOf(
        RegisteredClient("hum-1", "tisseria", CallerType.H2M),
        RegisteredClient("mac-1", "escalia", CallerType.M2M),
      ),
    )

    assertThat(holder.findByClientId("mac-1")?.productId).isEqualTo("escalia")
    assertThat(holder.allClients()).hasSize(2)
    assertThat(holder.refreshedAt()).isNotNull()
  }
}