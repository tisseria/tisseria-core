package com.tisseria.job.infra.config

import com.mongodb.client.MongoClient
import com.mongodb.client.MongoClients
import com.tisseria.job.application.workflow.OutboxRelayService
import com.tisseria.job.infra.primary.schedule.RelayTick
import com.tisseria.job.infra.secondary.kafka.KafkaOutboxPublisher
import com.tisseria.job.infra.secondary.mongo.MongoOutboxStore
import java.time.Clock
import java.time.ZoneOffset
import java.util.Properties
import org.apache.kafka.clients.producer.KafkaProducer
import org.apache.kafka.clients.producer.ProducerConfig
import org.apache.kafka.common.serialization.StringSerializer
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.ObjectProvider
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler
import org.springframework.scheduling.support.CronExpression
import org.springframework.scheduling.support.CronTrigger

@Configuration
@EnableConfigurationProperties(JobProperties::class)
class JobConfig {

  @Bean
  @ConditionalOnMissingBean(Clock::class)
  fun clock(): Clock = Clock.systemUTC()

  @Bean(destroyMethod = "close")
  @ConditionalOnExpression("'\${tisseria.job.kafka.bootstrap-servers:}' != ''")
  fun outboxProducer(properties: JobProperties): KafkaProducer<String, String> {
    val producerProperties = Properties()
    producerProperties[ProducerConfig.BOOTSTRAP_SERVERS_CONFIG] = properties.kafka.bootstrapServers
    producerProperties[ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG] = StringSerializer::class.java.name
    producerProperties[ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG] = StringSerializer::class.java.name
    producerProperties[ProducerConfig.ACKS_CONFIG] = "all"
    return KafkaProducer(producerProperties)
  }

  @Bean(destroyMethod = "close")
  fun outboxMongo(properties: JobProperties, producer: ObjectProvider<KafkaProducer<String, String>>): OutboxMongoConnections {
    if (producer.ifAvailable == null) {
      return OutboxMongoConnections(emptyMap())
    }
    val clients =
      properties.relays
        .map { it.uri.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
        .associateWith { MongoClients.create(it) }
    return OutboxMongoConnections(clients)
  }

  @Bean
  fun relayRuntimes(
    properties: JobProperties,
    mongo: OutboxMongoConnections,
    producer: ObjectProvider<KafkaProducer<String, String>>,
    clock: Clock,
  ): RelayRuntimes {
    val kafka = producer.ifAvailable
    if (kafka == null) {
      log.info("job.relay.idle reason=kafka")
      return RelayRuntimes(emptyList())
    }
    val runtimes = properties.relays.mapNotNull { relay ->
      val uri = relay.uri.trim()
      if (uri.isEmpty()) {
        log.info("job.relay.idle name={} reason=uri", relay.name)
        return@mapNotNull null
      }
      val ttlSeconds = ttlSeconds(relay.ttl)
      CronExpression.parse(relay.cron)
      val store = MongoOutboxStore(mongo.client(uri), relay.database, relay.collection)
      store.ensureIndexes(ttlSeconds)
      val api =
        OutboxRelayService(
          store = store,
          publisher = KafkaOutboxPublisher(kafka),
          topic = relay.topic,
          eventType = relay.eventType,
          productId = relay.productId,
          clock = clock,
        )
      log.info("job.relay.started name={} cron={} topic={}", relay.name, relay.cron, relay.topic)
      RelayRuntime(
        name = relay.name,
        cron = relay.cron,
        api = api,
        tick = RelayTick(api),
        store = store,
        client = mongo.client(uri),
        database = relay.database,
        collection = relay.collection,
        eventType = relay.eventType,
        productId = relay.productId,
        topic = relay.topic,
        bootstrapServers = properties.kafka.bootstrapServers,
      )
    }
    return RelayRuntimes(runtimes)
  }

  @Bean(destroyMethod = "shutdown")
  fun relayScheduler(runtimes: RelayRuntimes): ThreadPoolTaskScheduler {
    val scheduler = ThreadPoolTaskScheduler()
    scheduler.poolSize = runtimes.all.size.coerceAtLeast(1)
    scheduler.setThreadNamePrefix("outbox-relay-")
    scheduler.initialize()
    runtimes.all.forEach { runtime ->
      scheduler.schedule({ runtime.tick.run() }, CronTrigger(runtime.cron, ZoneOffset.UTC))
    }
    return scheduler
  }

  companion object {
    private val log = LoggerFactory.getLogger(JobConfig::class.java)

    fun ttlSeconds(ttl: String): Long {
      val match = TTL.matchEntire(ttl.trim()) ?: error("ttl must look like 7d")
      return match.groupValues[1].toLong() * 24 * 60 * 60
    }

    private val TTL = Regex("(\\d+)d")
  }
}

class OutboxMongoConnections(
  private val clients: Map<String, MongoClient>,
) : AutoCloseable {
  fun client(uri: String): MongoClient = clients.getValue(uri)

  override fun close() {
    clients.values.forEach { it.close() }
  }
}
