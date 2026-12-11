package com.tisseria.job.tester.unit

import com.tisseria.job.domain.model.OutboxMessage
import com.tisseria.job.domain.spi.OutboxStoreSpi
import java.time.Instant

class InMemoryOutboxStore : OutboxStoreSpi {
  private val rows = mutableListOf<Row>()

  override fun pending(eventType: String, productId: String): List<OutboxMessage> =
    rows
      .filter { row ->
        row.eventType == eventType &&
          row.publishedAt == null &&
          (productId.isBlank() || row.productId == productId)
      }
      .sortedBy { it.id }
      .map { OutboxMessage(id = it.id, payload = it.payload) }

  override fun markPublished(id: String, publishedAt: Instant) {
    val index = rows.indexOfFirst { it.id == id }
    rows[index] = rows[index].copy(publishedAt = publishedAt)
  }

  fun append(id: String, eventType: String, productId: String, payload: String) {
    rows += Row(id = id, eventType = eventType, productId = productId, payload = payload, publishedAt = null)
  }

  fun publishedAt(id: String): Instant? = rows.first { it.id == id }.publishedAt

  fun clear() {
    rows.clear()
  }

  private data class Row(
    val id: String,
    val eventType: String,
    val productId: String,
    val payload: String,
    val publishedAt: Instant?,
  )
}
