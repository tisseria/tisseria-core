package com.tisseria.iam.infra.secondary.mongo

import com.mongodb.client.MongoClient
import com.mongodb.client.MongoCollection
import com.mongodb.client.model.Filters
import com.mongodb.client.model.IndexOptions
import com.mongodb.client.model.Indexes
import com.mongodb.client.model.ReplaceOptions
import com.tisseria.iam.domain.model.ProductRole
import com.tisseria.iam.domain.model.RolePermission
import com.tisseria.iam.domain.spi.RoleRepositorySpi
import org.bson.Document
import org.bson.types.ObjectId

class MongoProductRoleRepository(
  private val client: MongoClient,
  private val databaseName: String,
) : RoleRepositorySpi {
  override fun resolvePermissions(productId: String, roles: Set<String>): Set<String> =
    resolveGrants(productId, roles).mapTo(linkedSetOf()) { it.code }

  override fun resolveGrants(productId: String, roles: Set<String>): List<RolePermission> {
    val product = productId.trim().lowercase()
    return roles.flatMap { code -> find(product, code)?.permissions.orEmpty() }
  }

  override fun knowsRole(productId: String, role: String): Boolean = find(productId, role) != null

  override fun principalRole(productId: String): String? =
    list(productId).firstOrNull { it.principal }?.code

  override fun find(productId: String, code: String): ProductRole? {
    val document = read(byProductAndCode(productId, code)) ?: return null
    return toRole(document)
  }

  override fun list(productId: String): List<ProductRole> =
    readMany(Filters.eq("productId", productId.trim().lowercase())).map { toRole(it) }.sortedBy { it.code }

  override fun save(role: ProductRole) {
    val normalized = role.normalized()
    val existing = read(byProductAndCode(normalized.productId, normalized.code))
    val id = objectId(existing)
    val document = roleDocument(normalized, id)
    val options = ReplaceOptions().upsert(true)
    val session = MongoMembershipSession.get()
    if (session == null) {
      collection().replaceOne(Filters.eq("_id", id), document, options)
    } else {
      collection().replaceOne(session, Filters.eq("_id", id), document, options)
    }
  }

  /** Rewrites legacy `_id` values such as `tisseria|OWNER` to an ObjectId, keeping `code`. */
  fun migrateLegacyRoleIds() {
    val legacy = collection().find().into(mutableListOf()).filter { it["_id"] !is ObjectId }
    for (document in legacy) {
      val oldId = document["_id"]
      val copy = Document(document).append("_id", ObjectId())
      collection().insertOne(copy)
      collection().deleteOne(Filters.eq("_id", oldId))
    }
    collection().createIndex(
      Indexes.compoundIndex(Indexes.ascending("productId"), Indexes.ascending("code")),
      IndexOptions().unique(true).name("productId_1_code_1"),
    )
  }

  private fun read(query: org.bson.conversions.Bson): Document? {
    val session = MongoMembershipSession.get()
    return if (session == null) collection().find(query).first() else collection().find(session, query).first()
  }

  private fun readMany(query: org.bson.conversions.Bson): List<Document> {
    val session = MongoMembershipSession.get()
    val found = if (session == null) collection().find(query) else collection().find(session, query)
    return found.into(mutableListOf())
  }

  private fun collection(): MongoCollection<Document> =
    client.getDatabase(databaseName).getCollection(COLLECTION)

  private fun byProductAndCode(productId: String, code: String) =
    Filters.and(Filters.eq("productId", productId.trim().lowercase()), Filters.eq("code", code.trim()))

  private fun objectId(existing: Document?): ObjectId {
    val current = existing?.get("_id")
    if (current is ObjectId) return current
    if (current != null) {
      val session = MongoMembershipSession.get()
      if (session == null) collection().deleteOne(Filters.eq("_id", current))
      else collection().deleteOne(session, Filters.eq("_id", current))
    }
    return ObjectId()
  }

  private fun roleDocument(role: ProductRole, id: ObjectId): Document =
    Document()
      .append("_id", id)
      .append("productId", role.productId)
      .append("code", role.code)
      .append("name", role.name)
      .append("description", role.description)
      .append("catalogVersion", role.catalogVersion)
      .append("principal", role.principal)
      .append(
        "permissions",
        role.permissions.map { permission ->
          Document("code", permission.code)
            .append("commercialFeature", permission.commercialFeature)
            .append("copiedFromCatalog", permission.copiedFromCatalog)
        },
      )

  private fun toRole(document: Document): ProductRole {
    val permissions =
      document.getList("permissions", Document::class.java).orEmpty().map { permission ->
        RolePermission(
          code = permission.getString("code"),
          commercialFeature = permission.getString("commercialFeature"),
          copiedFromCatalog = permission.getBoolean("copiedFromCatalog") ?: false,
        )
      }
    return ProductRole(
      productId = document.getString("productId"),
      code = document.getString("code"),
      name = document.getString("name"),
      description = document.getString("description") ?: "",
      permissions = permissions,
      catalogVersion = document.getString("catalogVersion") ?: "",
      principal = document.getBoolean("principal") ?: false,
    ).normalized()
  }

  companion object {
    const val COLLECTION: String = "roles"
  }
}
