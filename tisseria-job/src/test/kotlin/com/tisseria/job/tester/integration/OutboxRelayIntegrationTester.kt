package com.tisseria.job.tester.integration

import com.tisseria.job.application.workflow.OutboxRelayService
import com.tisseria.job.domain.api.OutboxRelayApi
import com.tisseria.job.infra.config.RelayRuntime
import com.tisseria.job.infra.secondary.kafka.KafkaOutboxPublisher
import com.tisseria.job.tester.OutboxRelayTester
import java.time.Clock
import java.time.Duration
import java.util.Date
import java.util.Properties
import org.apache.kafka.clients.consumer.ConsumerConfig
import org.apache.kafka.clients.consumer.KafkaConsumer
import org.apache.kafka.clients.producer.KafkaProducer
import org.apache.kafka.clients.producer.ProducerConfig
import org.apache.kafka.common.serialization.StringDeserializer
import org.apache.kafka.common.serialization.StringSerializer
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.bson.Document

class OutboxRelayIntegrationTester(
  private val runtime: RelayRuntime,
) : OutboxRelayTester {
  private var failing: OutboxRelayApi? = null
  private var failingProducer: KafkaProducer<String, String>? = null

  override fun clear() {
    failing = null
    failingProducer?.close(Duration.ZERO)
    failingProducer = null
    collection().deleteMany(Document())
  }

  override fun givenPending(id: String, productId: String, payload: String) {
    collection().insertOne(
      Document("_id", id)
        .append("eventType", runtime.eventType)
        .append("productId", productId)
        .append("payload", payload)
        .append("publishedAt", null),
    )
  }

  override fun publish() {
    (failing ?: runtime.api).publishPending()
  }

  override fun failBroker() {
    val properties = Properties()
    properties[ProducerConfig.BOOTSTRAP_SERVERS_CONFIG] = "127.0.0.1:1"
    properties[ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG] = StringSerializer::class.java.name
    properties[ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG] = StringSerializer::class.java.name
    properties[ProducerConfig.MAX_BLOCK_MS_CONFIG] = 1000
    properties[ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG] = 1000
    properties[ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG] = 2000
    properties[ProducerConfig.LINGER_MS_CONFIG] = 0
    val producer = KafkaProducer<String, String>(properties)
    failingProducer = producer
    failing =
      OutboxRelayService(
        store = runtime.store,
        publisher = KafkaOutboxPublisher(producer),
        topic = runtime.topic,
        eventType = runtime.eventType,
        productId = runtime.productId,
        clock = Clock.systemUTC(),
      )
  }

  override fun publishExpectingFailure() {
    assertThatThrownBy { publish() }.isInstanceOf(Exception::class.java)
  }

  override fun assertSent(id: String, payload: String) {
    val document = collection().find(Document("_id", id)).first()
    assertThat(document).isNotNull
    assertThat(document!!.get("publishedAt")).isInstanceOf(Date::class.java)
    assertThat(readTopic(id)).isEqualTo(payload)
  }

  override fun assertStillPending(id: String) {
    val document = collection().find(Document("_id", id)).first()
    assertThat(document).isNotNull
    assertThat(document!!.get("publishedAt")).isNull()
  }

  private fun collection() =
    runtime.client.getDatabase(runtime.database).getCollection(runtime.collection)

  private fun readTopic(id: String): String {
    val properties = Properties()
    properties[ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG] = runtime.bootstrapServers
    properties[ConsumerConfig.GROUP_ID_CONFIG] = "outbox-it-$id-${System.nanoTime()}"
    properties[ConsumerConfig.AUTO_OFFSET_RESET_CONFIG] = "earliest"
    properties[ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG] = StringDeserializer::class.java.name
    properties[ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG] = StringDeserializer::class.java.name
    KafkaConsumer<String, String>(properties).use { consumer ->
      consumer.subscribe(listOf(runtime.topic))
      val deadline = System.nanoTime() + Duration.ofSeconds(20).toNanos()
      while (System.nanoTime() < deadline) {
        val found = consumer.poll(Duration.ofMillis(500)).firstOrNull { it.key() == id }
        if (found != null) {
          return found.value()
        }
      }
    }
    error("Kafka did not deliver $id")
  }
}
