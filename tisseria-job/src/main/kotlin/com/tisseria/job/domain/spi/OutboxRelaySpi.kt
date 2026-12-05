package com.tisseria.job.domain.spi

import com.tisseria.job.domain.model.OutboxMessage
import java.time.Instant

interface OutboxStoreSpi {
  fun pending(eventType: String, productId: String): List<OutboxMessage>

  fun markPublished(id: String, publishedAt: Instant)
}

interface OutboxPublisherSpi {
  fun publish(topic: String, id: String, payload: String)
}
