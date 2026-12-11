package com.tisseria.iam.infra.primary.messaging

import com.tisseria.iam.application.workflow.OwnerPermissionReconciliationService
import java.time.Duration
import java.util.Properties
import java.util.concurrent.atomic.AtomicBoolean
import org.apache.kafka.clients.consumer.ConsumerConfig
import org.apache.kafka.clients.consumer.KafkaConsumer
import org.apache.kafka.common.serialization.StringDeserializer
import org.slf4j.LoggerFactory

class CatalogPermissionUpdatedConsumer(
  private val bootstrapServers: String,
  private val topic: String,
  private val reconciliation: OwnerPermissionReconciliationService,
) : AutoCloseable {
  private val running = AtomicBoolean(true)
  private val thread = Thread(::loop, "catalog-permission-updated").apply { isDaemon = true }

  fun start() {
    thread.start()
  }

  override fun close() {
    running.set(false)
    thread.interrupt()
  }

  private fun loop() {
    val properties = Properties()
    properties[ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG] = bootstrapServers
    properties[ConsumerConfig.GROUP_ID_CONFIG] = "tisseria-iam-catalog-permission"
    properties[ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG] = StringDeserializer::class.java.name
    properties[ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG] = StringDeserializer::class.java.name
    properties[ConsumerConfig.AUTO_OFFSET_RESET_CONFIG] = "earliest"
    properties[ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG] = "false"
    while (running.get()) {
      try {
        KafkaConsumer<String, String>(properties).use { consumer ->
          consumer.subscribe(listOf(topic))
          while (running.get()) {
            val records = consumer.poll(Duration.ofSeconds(2))
            if (!records.isEmpty) {
              reconciliation.reconcile()
              consumer.commitSync()
            }
          }
        }
      } catch (_: InterruptedException) {
        return
      } catch (exception: Exception) {
        if (!running.get()) {
          return
        }
        log.warn("iam.catalog_permission.consumer_retry reason={}", exception.javaClass.simpleName)
        sleepQuietly()
      }
    }
  }

  private fun sleepQuietly() {
    try {
      Thread.sleep(5_000)
    } catch (_: InterruptedException) {
      Thread.currentThread().interrupt()
    }
  }

  companion object {
    private val log = LoggerFactory.getLogger(CatalogPermissionUpdatedConsumer::class.java)
  }
}
