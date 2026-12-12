package com.tisseria.gateway.infra.access

import com.tisseria.gateway.config.GatewayProperties
import org.apache.kafka.clients.consumer.ConsumerConfig
import org.apache.kafka.clients.consumer.KafkaConsumer
import org.apache.kafka.common.errors.WakeupException
import org.apache.kafka.common.serialization.StringDeserializer
import org.slf4j.LoggerFactory
import org.springframework.context.SmartLifecycle
import org.springframework.stereotype.Component
import java.time.Duration
import java.util.Properties

@Component
class AccessContextInvalidationConsumer(
  private val properties: GatewayProperties,
  private val handler: AccessContextInvalidationHandler,
) : SmartLifecycle {
  @Volatile
  private var running = false
  private var worker: Thread? = null
  private var consumer: KafkaConsumer<String, String>? = null

  override fun start() {
    val settings = properties.accessContext.invalidation
    if (!settings.enabled || settings.bootstrapServers.isBlank() || settings.topic.isBlank()) {
      return
    }
    val config = Properties()
    config[ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG] = settings.bootstrapServers
    config[ConsumerConfig.GROUP_ID_CONFIG] = settings.groupId
    config[ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG] = StringDeserializer::class.java.name
    config[ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG] = StringDeserializer::class.java.name
    config[ConsumerConfig.AUTO_OFFSET_RESET_CONFIG] = "latest"
    config[ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG] = "true"
    val kafka = KafkaConsumer<String, String>(config)
    kafka.subscribe(listOf(settings.topic))
    consumer = kafka
    running = true
    worker =
      Thread(
        {
          while (running) {
            try {
              kafka.poll(Duration.ofSeconds(1)).forEach { record -> handler.onMessage(record.value()) }
            } catch (_: WakeupException) {
              if (!running) {
                break
              }
            } catch (ex: Exception) {
              log.warn("gateway.access_context.invalidation.poll_failed", ex)
            }
          }
        },
        "access-context-invalidation",
      ).also {
        it.isDaemon = true
        it.start()
      }
  }

  override fun stop() {
    running = false
    consumer?.wakeup()
    worker?.join(2_000)
    runCatching { consumer?.close() }
    consumer = null
    worker = null
  }

  override fun isRunning(): Boolean = running

  companion object {
    private val log = LoggerFactory.getLogger(AccessContextInvalidationConsumer::class.java)
  }
}
