package com.tisseria.job.tester.unit

import com.tisseria.job.domain.spi.OutboxPublisherSpi

class RecordingOutboxPublisher : OutboxPublisherSpi {
  val sent = mutableListOf<Sent>()
  var unavailable: Boolean = false

  override fun publish(topic: String, id: String, payload: String) {
    if (unavailable) {
      throw IllegalStateException("Broker unavailable")
    }
    sent += Sent(topic = topic, id = id, payload = payload)
  }

  fun clear() {
    sent.clear()
    unavailable = false
  }

  data class Sent(
    val topic: String,
    val id: String,
    val payload: String,
  )
}
