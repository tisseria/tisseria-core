package com.tisseria.job.suite

import com.tisseria.job.JobApplication
import com.tisseria.job.infra.config.RelayRuntimes
import com.tisseria.job.tester.integration.OutboxRelayIntegrationTester
import com.tisseria.job.usecase.OutboxRelayUseCase
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.testcontainers.containers.GenericContainer
import org.testcontainers.kafka.KafkaContainer
import org.testcontainers.utility.DockerImageName

@SpringBootTest(classes = [JobApplication::class])
class OutboxRelayUseCaseIT(
  @Autowired runtimes: RelayRuntimes,
) : OutboxRelayUseCase() {
  override val tester = OutboxRelayIntegrationTester(runtimes.all.single())

  companion object {
    private val mongo =
      GenericContainer(DockerImageName.parse("mongo:7.0")).withExposedPorts(27017)

    private val kafka = KafkaContainer(DockerImageName.parse("apache/kafka-native:3.8.1"))

    init {
      mongo.start()
      kafka.start()
    }

    @DynamicPropertySource
    @JvmStatic
    fun register(registry: DynamicPropertyRegistry) {
      val host = mongo.host
      val port = mongo.getMappedPort(27017)
      registry.add("tisseria.job.kafka.bootstrap-servers") { kafka.bootstrapServers }
      registry.add("tisseria.job.relays[0].name") { "access-invalidation-escalia" }
      registry.add("tisseria.job.relays[0].uri") { "mongodb://$host:$port" }
      registry.add("tisseria.job.relays[0].database") { "tisseria-iam" }
      registry.add("tisseria.job.relays[0].collection") { "outbox" }
      registry.add("tisseria.job.relays[0].eventType") { "AccessContextInvalidated" }
      registry.add("tisseria.job.relays[0].productId") { "escalia" }
      registry.add("tisseria.job.relays[0].topic") { "tisseria.dev.iam.escalia.events" }
      registry.add("tisseria.job.relays[0].cron") { "0 0 0 1 1 *" }
      registry.add("tisseria.job.relays[0].ttl") { "7d" }
    }
  }
}
