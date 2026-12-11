package com.tisseria.job.infra.secondary.mongo

import com.mongodb.client.MongoClient
import com.mongodb.client.MongoCollection
import com.mongodb.client.model.Filters
import com.mongodb.client.model.IndexOptions
import com.mongodb.client.model.Indexes
import com.mongodb.client.model.Sorts
import com.mongodb.client.model.Updates
import com.tisseria.job.domain.model.OutboxMessage
import com.tisseria.job.domain.spi.OutboxStoreSpi
import java.time.Instant
import java.util.Date
import java.util.concurrent.TimeUnit
import org.bson.Document

class MongoOutboxStore(
  private val client: MongoClient,
  private val databaseName: String,
  private val collectionName: String,
) : OutboxStoreSpi {
  fun ensureIndexes(ttlSeconds: Long) {
    val rows = collection()
    rows.createIndex(Indexes.ascending("eventType", "productId", "publishedAt"))
    rows.createIndex(
      Indexes.ascending("publishedAt"),
      IndexOptions().expireAfter(ttlSeconds, TimeUnit.SECONDS),
    )
  }

  override fun pending(eventType: String, productId: String): List<OutboxMessage> {
    val clauses =
      mutableListOf(
        Filters.eq("eventType", eventType),
        Filters.eq("publishedAt", null),
      )
    if (productId.isNotBlank()) {
      clauses.add(Filters.eq("productId", productId))
    }
    val query = Filters.and(clauses)
    return collection().find(query).sort(Sorts.ascending("_id")).map { document ->
      val id = document.getString("_id")
      val payload = document.getString("payload") ?: error("outbox row $id has no payload")
      OutboxMessage(id = id, payload = payload)
    }.into(mutableListOf())
  }

  override fun markPublished(id: String, publishedAt: Instant) {
    collection().updateOne(
      Filters.eq("_id", id),
      Updates.set("publishedAt", Date.from(publishedAt)),
    )
  }

  private fun collection(): MongoCollection<Document> =
    client.getDatabase(databaseName).getCollection(collectionName)
}
