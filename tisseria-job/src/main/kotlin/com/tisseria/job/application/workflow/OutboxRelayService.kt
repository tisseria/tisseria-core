package com.tisseria.job.application.workflow

import com.tisseria.job.domain.api.OutboxRelayApi
import com.tisseria.job.domain.spi.OutboxPublisherSpi
import com.tisseria.job.domain.spi.OutboxStoreSpi
import java.time.Clock
import org.slf4j.LoggerFactory

class OutboxRelayService(
  private val store: OutboxStoreSpi,
  private val publisher: OutboxPublisherSpi,
  private val topic: String,
  private val eventType: String,
  private val productId: String,
  private val clock: Clock,
) : OutboxRelayApi {
  override fun publishPending() {
    store.pending(eventType, productId).forEach { message ->
      publisher.publish(topic, message.id, message.payload)
      store.markPublished(message.id, clock.instant())
      log.info(
        "job.outbox.published id={} eventType={} product={} topic={}",
        message.id,
        eventType,
        productId,
        topic,
      )
    }
  }

  companion object {
    private val log = LoggerFactory.getLogger(OutboxRelayService::class.java)
  }
}
