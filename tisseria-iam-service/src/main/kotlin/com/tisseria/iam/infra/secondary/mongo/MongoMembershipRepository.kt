package com.tisseria.iam.infra.secondary.mongo

import com.mongodb.MongoWriteException
import com.mongodb.client.MongoClient
import com.mongodb.client.MongoCollection
import com.mongodb.client.model.ReplaceOptions
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.ActiveMembership
import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.domain.model.MembershipState
import com.tisseria.iam.domain.spi.MembershipRepositorySpi
import com.mongodb.client.model.Filters.and
import com.mongodb.client.model.Filters.elemMatch
import com.mongodb.client.model.Filters.eq
import com.mongodb.client.model.Filters.exists
import com.mongodb.client.model.Filters.ne
import com.mongodb.client.model.IndexOptions
import com.mongodb.client.model.Indexes
import org.bson.Document

class MongoMembershipRepository(
  private val client: MongoClient,
  private val databaseName: String,
) : MembershipRepositorySpi {
  init {
    dropObsoleteIndexes()
    foldFlatSeats()
    collection().createIndex(Indexes.ascending("externalId"), IndexOptions().unique(true))
    collection().createIndex(Indexes.ascending("seats.membershipId"), IndexOptions().unique(true))
  }

  override fun findMembershipByMembershipId(productId: String, tenantId: String, membershipId: String): ActiveMembership? =
    findByMembershipId(productId, tenantId, membershipId)?.toActiveMembership()

  override fun findMembershipByExternalId(productId: String, tenantId: String, externalId: String): ActiveMembership? =
    findByExternalId(productId, tenantId, externalId)?.toActiveMembership()

  override fun findByMembershipId(productId: String, tenantId: String, membershipId: String): Membership? {
    val id = membershipId.trim()
    if (id.isEmpty()) return null
    val document = read(eq("seats.membershipId", id)) ?: return null
    return MembershipDocument.seat(document, productId, tenantId, id)
  }

  override fun findByExternalId(productId: String, tenantId: String, externalId: String): Membership? {
    val subject = externalId.trim()
    if (subject.isEmpty()) return null
    val product = productId.trim().lowercase()
    val tenant = tenantId.trim()
    val bySubject =
      read(
        and(
          eq("externalId", subject),
          elemMatch("seats", and(eq("productId", product), eq("tenantId", tenant))),
        ),
      )
    if (bySubject != null) return MembershipDocument.seat(bySubject, product, tenant)
    val byIdentifier =
      read(
        elemMatch(
          "seats",
          and(eq("productId", product), eq("tenantId", tenant), eq("securityIdentifiers", subject)),
        ),
      ) ?: return null
    return MembershipDocument.seat(byIdentifier, product, tenant)
  }

  override fun listByTenant(productId: String, tenantId: String): List<Membership> {
    val product = productId.trim().lowercase()
    val tenant = tenantId.trim()
    return readMany(elemMatch("seats", and(eq("productId", product), eq("tenantId", tenant))))
      .mapNotNull { MembershipDocument.seat(it, product, tenant) }
  }

  override fun listByProduct(productId: String): List<Membership> {
    val product = productId.trim().lowercase()
    return readMany(eq("seats.productId", product)).flatMap { document ->
      MembershipDocument.readAll(document).filter { it.productId == product }
    }
  }

  override fun listActiveByProductAndExternalId(productId: String, externalId: String): List<Membership> {
    val product = productId.trim().lowercase()
    val subject = externalId.trim()
    if (subject.isEmpty()) return emptyList()
    val document = read(eq("externalId", subject)) ?: return emptyList()
    return MembershipDocument.readAll(document).filter { it.productId == product && it.state == MembershipState.ACTIVE }
  }

  override fun listByExternalId(externalId: String): List<Membership> {
    val subject = externalId.trim()
    if (subject.isEmpty()) return emptyList()
    val document = read(eq("externalId", subject)) ?: return emptyList()
    return MembershipDocument.readAll(document)
  }

  override fun save(membership: Membership) {
    val normalized = membership.normalized()
    if (normalized.username != null) {
      val taken =
        read(
          and(
            ne("externalId", normalized.externalId),
            eq("username", normalized.username),
            elemMatch("seats", and(eq("productId", normalized.productId), eq("tenantId", normalized.tenantId))),
          ),
        )
      if (taken != null) {
        throw IamException(IamErrorCode.MEMBERSHIP_CONFLICT, "Membership already exists for this identity on the tenant")
      }
    }
    val existing =
      read(eq("externalId", normalized.externalId)).takeIf { normalized.externalId.isNotEmpty() }
        ?: read(eq("seats.membershipId", normalized.membershipId))
    val document = MembershipDocument.write(existing, normalized)
    val options = ReplaceOptions().upsert(true)
    val filter = eq("_id", document.getObjectId("_id"))
    try {
      val session = MongoMembershipSession.get()
      if (session == null) {
        collection().replaceOne(filter, document, options)
      } else {
        collection().replaceOne(session, filter, document, options)
      }
    } catch (ex: MongoWriteException) {
      if (ex.error.code != 11000) throw ex
      throw IamException(IamErrorCode.MEMBERSHIP_CONFLICT, "Membership already exists for this identity on the tenant")
    }
  }

  private fun foldFlatSeats() {
    val flat = readMany(and(exists("productId", true), exists("seats", false)))
    if (flat.isEmpty()) return
    val grouped = flat.groupBy { it.getString("externalId")?.trim().orEmpty() }
    grouped.forEach { (externalId, seats) ->
      var person =
        if (externalId.isEmpty()) null else read(eq("externalId", externalId))
      seats.forEach { seat ->
        val membership = MembershipDocument.readAll(seat).firstOrNull() ?: return@forEach
        person = MembershipDocument.write(person, membership)
      }
      val document = person ?: return@forEach
      val filter = eq("_id", document.getObjectId("_id"))
      collection().replaceOne(filter, document, ReplaceOptions().upsert(true))
      seats.mapNotNull { it.getObjectId("_id") }
        .filter { it != document.getObjectId("_id") }
        .forEach { collection().deleteOne(eq("_id", it)) }
    }
  }

  private fun dropObsoleteIndexes() {
    val drop =
      setOf(
        "productId_1_tenantId_1_externalId_1",
        "membershipId_1",
        "productId_1_tenantId_1_username_1",
        "productId_1_tenantId_1_email_1",
        "productId_1_tenantId_1_userId_1",
      )
    collection().listIndexes().forEach { index ->
      val name = index.getString("name") ?: return@forEach
      if (name in drop) collection().dropIndex(name)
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

  private fun Membership.toActiveMembership(): ActiveMembership =
    ActiveMembership(
      productId = productId,
      tenantId = tenantId,
      membershipId = membershipId,
      externalId = externalId,
      roles = roles,
      membershipActive = state == MembershipState.ACTIVE,
      securityIdentifiers = securityIdentifiers,
    )

  companion object {
    const val COLLECTION: String = "membership"
  }
}