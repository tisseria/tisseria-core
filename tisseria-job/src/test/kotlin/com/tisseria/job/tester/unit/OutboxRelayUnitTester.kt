package com.tisseria.job.tester.unit

import com.tisseria.job.application.workflow.OutboxRelayService
import com.tisseria.job.tester.OutboxRelayTester
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy

class OutboxRelayUnitTester : OutboxRelayTester {
  private val store = InMemoryOutboxStore()
  private val publisher = RecordingOutboxPublisher()
  private val relay =
    OutboxRelayService(
      store = store,
      publisher = publisher,
      topic = TOPIC,
      eventType = EVENT_TYPE,
      productId = "escalia",
      clock = Clock.fixed(Instant.parse("2026-12-04T12:00:01Z"), ZoneOffset.UTC),
    )

  override fun clear() {
    store.clear()
    publisher.clear()
  }

  override fun givenPending(id: String, productId: String, payload: String) {
    store.append(id = id, eventType = EVENT_TYPE, productId = productId, payload = payload)
  }

  override fun publish() {
    relay.publishPending()
  }

  override fun failBroker() {
    publisher.unavailable = true
  }

  override fun publishExpectingFailure() {
    assertThatThrownBy { publish() }
      .isInstanceOf(IllegalStateException::class.java)
      .hasMessageContaining("Broker unavailable")
  }

  override fun assertSent(id: String, payload: String) {
    assertThat(publisher.sent).containsExactly(RecordingOutboxPublisher.Sent(TOPIC, id, payload))
    assertThat(store.publishedAt(id)).isEqualTo(Instant.parse("2026-12-04T12:00:01Z"))
  }

  override fun assertStillPending(id: String) {
    assertThat(store.publishedAt(id)).isNull()
    assertThat(publisher.sent.map { it.id }).doesNotContain(id)
  }

  companion object {
    private const val TOPIC = "tisseria.dev.iam.escalia.events"
    private const val EVENT_TYPE = "AccessContextInvalidated"
  }
}
