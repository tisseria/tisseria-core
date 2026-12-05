package com.tisseria.iam.infra.secondary.mongo

import com.mongodb.client.MongoClient
import com.mongodb.client.MongoCollection
import com.mongodb.client.model.Filters
import com.mongodb.client.model.ReplaceOptions
import com.tisseria.iam.domain.model.ActiveMembership
import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.domain.model.MembershipOrigin
import com.tisseria.iam.domain.model.MembershipState
import com.tisseria.iam.domain.spi.MembershipRepositorySpi
import org.bson.Document

class MongoMembershipRepository(
  private val client: MongoClient,
  private val databaseName: String,
) : MembershipRepositorySpi {
  override fun findMembership(productId: String, tenantId: String, userId: String): ActiveMembership? =
    find(productId, tenantId, userId)?.let { membership ->
      ActiveMembership(
        productId = membership.productId,
        tenantId = membership.tenantId,
        userId = membership.userId,
        membershipId = membership.membershipId,
        roles = membership.roles,
        membershipActive = membership.state == MembershipState.ACTIVE,
        securityIdentifiers = membership.securityIdentifiers,
      )
    }

  override fun find(productId: String, tenantId: String, userId: String): Membership? {
    val document = read(filter(productId, tenantId, userId)) ?: return null
    return toMembership(document)
  }

  override fun listByTenant(productId: String, tenantId: String): List<Membership> {
    val product = productId.trim().lowercase()
    val tenant = tenantId.trim()
    val query = Filters.and(Filters.eq("productId", product), Filters.eq("tenantId", tenant))
    return readMany(query).map { toMembership(it) }
  }

  override fun listByProduct(productId: String): List<Membership> {
    val product = productId.trim().lowercase()
    return readMany(Filters.eq("productId", product)).map { toMembership(it) }
  }

  override fun save(membership: Membership) {
    val normalized = membership.normalized()
    val document =
      Document()
        .append("_id", id(normalized))
        .append("membershipId", normalized.membershipId)
        .append("productId", normalized.productId)
        .append("tenantId", normalized.tenantId)
        .append("userId", normalized.userId)
        .append("roles", normalized.roles.toList())
        .append("state", normalized.state.name)
        .append("origin", normalized.origin.name)
        .append("securityIdentifiers", normalized.securityIdentifiers.toList())
    val options = ReplaceOptions().upsert(true)
    val session = MongoMembershipSession.get()
    if (session == null) {
      collection().replaceOne(Filters.eq("_id", id(normalized)), document, options)
    } else {
      collection().replaceOne(session, Filters.eq("_id", id(normalized)), document, options)
    }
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

  private fun id(membership: Membership) = "${membership.productId}|${membership.tenantId}|${membership.userId}"

  private fun filter(productId: String, tenantId: String, userId: String) =
    Filters.eq("_id", "${productId.trim().lowercase()}|${tenantId.trim()}|${userId.trim()}")

  private fun toMembership(document: Document): Membership =
    Membership(
      membershipId = document.getString("membershipId"),
      productId = document.getString("productId"),
      tenantId = document.getString("tenantId"),
      userId = document.getString("userId"),
      roles = document.getList("roles", String::class.java).toSet(),
      state = MembershipState.valueOf(document.getString("state")),
      origin = MembershipOrigin.valueOf(document.getString("origin")),
      securityIdentifiers = (document.getList("securityIdentifiers", String::class.java) ?: emptyList()).toSet(),
    ).normalized()

  companion object {
    const val COLLECTION: String = "memberships"
  }
}
