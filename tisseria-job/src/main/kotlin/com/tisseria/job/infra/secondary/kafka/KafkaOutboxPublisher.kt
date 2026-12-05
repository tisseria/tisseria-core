package com.tisseria.job.infra.secondary.kafka

import com.tisseria.job.domain.spi.OutboxPublisherSpi
import org.apache.kafka.clients.producer.KafkaProducer
import org.apache.kafka.clients.producer.ProducerRecord

class KafkaOutboxPublisher(
  private val producer: KafkaProducer<String, String>,
) : OutboxPublisherSpi {
  override fun publish(topic: String, id: String, payload: String) {
    producer.send(ProducerRecord(topic, id, payload)).get()
  }
}
