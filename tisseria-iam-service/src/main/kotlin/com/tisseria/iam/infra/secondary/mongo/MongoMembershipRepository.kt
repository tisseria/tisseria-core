package com.tisseria.iam.infra.secondary.mongo

import com.mongodb.MongoWriteException
import com.mongodb.client.MongoClient
import com.mongodb.client.MongoCollection
import com.mongodb.client.model.Filters
import com.mongodb.client.model.ReplaceOptions
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.ActiveMembership
import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.domain.model.MembershipOrigin
import com.tisseria.iam.domain.model.MembershipState
import com.tisseria.iam.domain.spi.MembershipRepositorySpi
import com.mongodb.client.model.IndexOptions
import com.mongodb.client.model.Indexes
import java.time.Instant
import java.util.Date
import org.bson.Document
import org.bson.types.ObjectId

class MongoMembershipRepository(
  private val client: MongoClient,
  private val databaseName: String,
) : MembershipRepositorySpi {
  init {
    dropLegacyUserIndex()
    collection().createIndex(
      Indexes.ascending("productId", "tenantId", "externalId"),
      IndexOptions().unique(true),
    )
    collection().createIndex(
      Indexes.ascending("membershipId"),
      IndexOptions().unique(true),
    )
    collection().createIndex(
      Indexes.ascending("productId", "tenantId", "username"),
      IndexOptions().unique(true).partialFilterExpression(Filters.exists("username", true)),
    )
    collection().createIndex(
      Indexes.ascending("productId", "tenantId", "email"),
      IndexOptions().unique(true).partialFilterExpression(Filters.exists("email", true)),
    )
  }

  override fun findMembershipByMembershipId(productId: String, tenantId: String, membershipId: String): ActiveMembership? =
    findByMembershipId(productId, tenantId, membershipId)?.toActiveMembership()

  override fun findMembershipByExternalId(productId: String, tenantId: String, externalId: String): ActiveMembership? =
    findByExternalId(productId, tenantId, externalId)?.toActiveMembership()

  override fun findByMembershipId(productId: String, tenantId: String, membershipId: String): Membership? {
    val product = productId.trim().lowercase()
    val tenant = tenantId.trim()
    val id = membershipId.trim()
    val query =
      Filters.and(
        Filters.eq("productId", product),
        Filters.eq("tenantId", tenant),
        Filters.eq("membershipId", id),
      )
    val document = read(query) ?: return null
    return toMembership(document)
  }

  override fun findByExternalId(productId: String, tenantId: String, externalId: String): Membership? {
    val product = productId.trim().lowercase()
    val tenant = tenantId.trim()
    val subject = externalId.trim()
    if (subject.isEmpty()) {
      return null
    }
    val query =
      Filters.and(
        Filters.eq("productId", product),
        Filters.eq("tenantId", tenant),
        Filters.eq("externalId", subject),
      )
    read(query)?.let { return toMembership(it) }
    val legacy =
      Filters.and(
        Filters.eq("productId", product),
        Filters.eq("tenantId", tenant),
        Filters.eq("securityIdentifiers", subject),
      )
    val document = read(legacy) ?: return null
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

  override fun listActiveByProductAndExternalId(productId: String, externalId: String): List<Membership> {
    val product = productId.trim().lowercase()
    val subject = externalId.trim()
    if (subject.isEmpty()) {
      return emptyList()
    }
    val query =
      Filters.and(
        Filters.eq("productId", product),
        Filters.eq("externalId", subject),
        Filters.eq("state", MembershipState.ACTIVE.name),
      )
    return readMany(query).map { toMembership(it) }
  }

  override fun save(membership: Membership) {
    val normalized = membership.normalized()
    val existing =
      read(
        Filters.and(
          Filters.eq("productId", normalized.productId),
          Filters.eq("tenantId", normalized.tenantId),
          Filters.eq("externalId", normalized.externalId),
        ),
      ) ?: read(Filters.eq("membershipId", normalized.membershipId))
    val document =
      Document()
        .append("_id", existing?.getObjectId("_id") ?: ObjectId())
        .append("membershipId", normalized.membershipId)
        .append("productId", normalized.productId)
        .append("tenantId", normalized.tenantId)
        .append("externalId", normalized.externalId)
        .append("roles", normalized.roles.toList())
        .append("state", normalized.state.name)
        .append("origin", normalized.origin.name)
        .append("securityIdentifiers", normalized.securityIdentifiers.toList())
        .apply {
          (normalized.username ?: existing?.getString("username"))?.let { append("username", it) }
          (normalized.firstName ?: existing?.getString("firstName"))?.let { append("firstName", it) }
          (normalized.lastName ?: existing?.getString("lastName"))?.let { append("lastName", it) }
          (normalized.phoneNumber ?: existing?.getString("phoneNumber"))?.let { append("phoneNumber", it) }
          (normalized.email ?: existing?.getString("email"))?.let { append("email", it) }
          val created = normalized.createdAt ?: readInstant(existing, "createdAt") ?: Instant.now()
          append("createdAt", Date.from(created))
          (normalized.lastLoginAt ?: readInstant(existing, "lastLoginAt"))?.let { append("lastLoginAt", Date.from(it)) }
        }
    val options = ReplaceOptions().upsert(true)
    val filter = Filters.eq("_id", document.getObjectId("_id"))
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

  private fun dropLegacyUserIndex() {
    val legacy = "productId_1_tenantId_1_userId_1"
    val present = collection().listIndexes().any { it.getString("name") == legacy }
    if (present) collection().dropIndex(legacy)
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

  private fun toMembership(document: Document): Membership =
    Membership(
      membershipId = document.getString("membershipId"),
      productId = document.getString("productId"),
      tenantId = document.getString("tenantId"),
      roles = document.getList("roles", String::class.java).toSet(),
      state = parseState(document.getString("state")),
      origin = MembershipOrigin.valueOf(document.getString("origin")),
      securityIdentifiers = (document.getList("securityIdentifiers", String::class.java) ?: emptyList()).toSet(),
      externalId = document.getString("externalId")?.trim().orEmpty(),
      username = document.getString("username"),
      firstName = document.getString("firstName"),
      lastName = document.getString("lastName"),
      phoneNumber = document.getString("phoneNumber"),
      email = document.getString("email"),
      createdAt = readInstant(document, "createdAt"),
      lastLoginAt = readInstant(document, "lastLoginAt"),
    ).normalized()

  private fun readInstant(document: Document?, field: String): Instant? {
    if (document == null) return null
    return when (val value = document.get(field)) {
      is Date -> value.toInstant()
      is Instant -> value
      else -> null
    }
  }

  private fun parseState(raw: String): MembershipState =
    when (raw.trim().uppercase()) {
      "PENDING" -> MembershipState.INVITED
      else -> MembershipState.valueOf(raw)
    }

  companion object {
    const val COLLECTION: String = "membership"
  }
}