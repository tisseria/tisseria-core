package com.tisseria.job.infra.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties(prefix = "tisseria.job")
class JobProperties {
  var kafka: KafkaSettings = KafkaSettings()
  var relays: MutableList<RelaySettings> = mutableListOf()
}

class KafkaSettings {
  var bootstrapServers: String = ""
}

class RelaySettings {
  var name: String = ""
  var uri: String = ""
  var database: String = ""
  var collection: String = ""
  var eventType: String = ""
  var productId: String = ""
  var topic: String = ""
  var cron: String = ""
  var ttl: String = ""
}
