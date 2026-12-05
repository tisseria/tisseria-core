package com.tisseria.iam.infra.secondary.mongo

import com.mongodb.client.MongoClient
import com.mongodb.client.MongoCollection
import com.mongodb.client.model.Filters
import com.mongodb.client.model.ReplaceOptions
import com.tisseria.iam.domain.model.AccessContextInvalidated
import com.tisseria.iam.domain.spi.AccessInvalidationOutboxSpi
import com.tisseria.iam.infra.converter.AccessInvalidationJson
import org.bson.Document

class MongoAccessInvalidationOutbox(
  private val client: MongoClient,
  private val databaseName: String,
) : AccessInvalidationOutboxSpi {
  override fun append(event: AccessContextInvalidated) {
    val normalized = event.normalized()
    val document =
      Document()
        .append("_id", normalized.invalidationId)
        .append("eventType", AccessContextInvalidated.EVENT_TYPE)
        .append("productId", normalized.productId)
        .append("payload", AccessInvalidationJson.write(normalized))
        .append("publishedAt", null)
    val options = ReplaceOptions().upsert(true)
    val session = MongoMembershipSession.get()
    if (session == null) {
      collection().replaceOne(Filters.eq("_id", normalized.invalidationId), document, options)
    } else {
      collection().replaceOne(session, Filters.eq("_id", normalized.invalidationId), document, options)
    }
  }

  private fun collection(): MongoCollection<Document> =
    client.getDatabase(databaseName).getCollection(COLLECTION)

  companion object {
    const val COLLECTION: String = "outbox"
  }
}
