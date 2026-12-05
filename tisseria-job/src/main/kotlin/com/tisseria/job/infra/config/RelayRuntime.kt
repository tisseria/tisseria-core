package com.tisseria.job.infra.config

import com.mongodb.client.MongoClient
import com.tisseria.job.domain.api.OutboxRelayApi
import com.tisseria.job.domain.spi.OutboxStoreSpi
import com.tisseria.job.infra.primary.schedule.RelayTick

class RelayRuntime(
  val name: String,
  val cron: String,
  val api: OutboxRelayApi,
  val tick: RelayTick,
  val store: OutboxStoreSpi,
  val client: MongoClient,
  val database: String,
  val collection: String,
  val eventType: String,
  val productId: String,
  val topic: String,
  val bootstrapServers: String,
)

class RelayRuntimes(
  val all: List<RelayRuntime>,
)
