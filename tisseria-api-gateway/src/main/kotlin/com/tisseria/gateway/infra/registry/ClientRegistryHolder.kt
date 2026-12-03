package com.tisseria.gateway.infra.registry

import org.springframework.stereotype.Component
import java.time.Instant
import java.util.concurrent.atomic.AtomicReference

@Component
class ClientRegistryHolder {
  private val snapshot = AtomicReference(Snapshot.EMPTY)

  fun replace(clients: List<RegisteredClient>) {
  val byClientId = clients.associateBy { it.clientId }
  snapshot.set(
      Snapshot(
        clients = clients,
        byClientId = byClientId,
        refreshedAt = Instant.now(),
        refreshError = null,
      ),
    )
  }

  fun markRefreshFailed(error: String) {
    val current = snapshot.get()
    snapshot.set(current.copy(refreshError = error))
  }

  fun findByClientId(clientId: String): RegisteredClient? = snapshot.get().byClientId[clientId.trim()]

  fun currentSnapshot(): Snapshot = snapshot.get()

  fun allClients(): List<RegisteredClient> = snapshot.get().clients

  fun refreshedAt(): Instant? = snapshot.get().refreshedAt

  fun lastRefreshError(): String? = snapshot.get().refreshError

  data class Snapshot(
    val clients: List<RegisteredClient>,
    val byClientId: Map<String, RegisteredClient>,
    val refreshedAt: Instant?,
    val refreshError: String?,
  ) {
    companion object {
      val EMPTY = Snapshot(emptyList(), emptyMap(), null, null)
    }
  }
}