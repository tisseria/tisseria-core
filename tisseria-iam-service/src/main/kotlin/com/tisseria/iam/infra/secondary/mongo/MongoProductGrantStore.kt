package com.tisseria.iam.infra.secondary.mongo

import com.mongodb.MongoWriteException
import com.mongodb.ReadPreference
import com.mongodb.WriteConcern
import com.mongodb.client.MongoClient
import com.mongodb.client.model.Filters
import com.tisseria.iam.domain.api.ProductGrant
import com.tisseria.iam.domain.api.ProductGrantKey
import com.tisseria.iam.domain.spi.ProductGrantStore
import com.tisseria.iam.domain.spi.StoredProductGrant
import org.bson.Document

class MongoProductGrantStore(private val mongo: MongoClient, private val database: String) : ProductGrantStore {
  private fun collection() = mongo.getDatabase(database).getCollection("cross_product_grants")
    .withReadPreference(ReadPreference.primary())
    .withWriteConcern(WriteConcern.MAJORITY)

  override fun find(key: ProductGrantKey): StoredProductGrant? =
    collection().find(Filters.eq("_id", id(key))).first()?.let {
      StoredProductGrant(ProductGrant(it.getBoolean("productGlobal"), it.getList("tenantIds", String::class.java).toSet()),
        it.getLong("revision"))
    }

  override fun replace(key: ProductGrantKey, expectedRevision: Long?, grant: ProductGrant): Boolean {
    val selector = Filters.eq("_id", id(key))
    val document = Document("_id", id(key))
      .append("productGlobal", grant.productGlobal)
      .append("tenantIds", grant.tenantIds.sorted())
      .append("revision", (expectedRevision ?: 0L) + 1L)
    if (expectedRevision != null) {
      return collection().replaceOne(Filters.and(selector, Filters.eq("revision", expectedRevision)), document)
        .matchedCount == 1L
    }
    return try {
      collection().insertOne(document)
      true
    } catch (e: MongoWriteException) {
      if (e.error.code != 11000) throw e
      false
    }
  }

  private fun id(key: ProductGrantKey): Document = Document("sourceProductId", key.sourceProductId)
    .append("subject", key.subject)
    .append("targetProductId", key.targetProductId)
}
