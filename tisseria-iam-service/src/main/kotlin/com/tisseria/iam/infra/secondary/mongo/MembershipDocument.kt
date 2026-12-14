package com.tisseria.iam.infra.secondary.mongo

import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.domain.model.MembershipOrigin
import com.tisseria.iam.domain.model.MembershipState
import java.time.Instant
import java.util.Date
import org.bson.Document
import org.bson.types.ObjectId

/**
 * One membership document per externalId. The profile sits on the document.
 * Each seat carries the product, the tenant, the roles, the state and the origin.
 * Email and phone are not stored.
 */
internal object MembershipDocument {
  fun isPerson(document: Document): Boolean = document.get("seats") is List<*>

  fun isFlatSeat(document: Document): Boolean =
    !isPerson(document) && !document.getString("productId").isNullOrBlank()

  fun readAll(document: Document): List<Membership> {
    if (!isPerson(document)) {
      val seat = readFlat(document) ?: return emptyList()
      return listOf(seat)
    }
    return seatDocuments(document).mapNotNull { readSeat(document, it) }
  }

  fun seat(document: Document, productId: String, tenantId: String, membershipId: String? = null): Membership? {
    val product = productId.trim().lowercase()
    val tenant = tenantId.trim()
    val id = membershipId?.trim()?.takeIf { it.isNotEmpty() }
    return readAll(document).firstOrNull { membership ->
      membership.productId == product &&
        membership.tenantId == tenant &&
        (id == null || membership.membershipId == id)
    }
  }

  fun matchesSubject(document: Document, subject: String): Boolean {
    val key = subject.trim()
    if (key.isEmpty()) return false
    if (document.getString("externalId")?.trim() == key) return true
    return readAll(document).any { key in it.securityIdentifiers }
  }

  fun write(existing: Document?, membership: Membership): Document {
    val normalized = membership.normalized()
    val base = existing ?: Document().append("_id", ObjectId())
    val seats = seatDocuments(base).toMutableList()
    val incoming = seatDocument(normalized, seats)
    val index =
      seats.indexOfFirst { seat ->
        seat.getString("membershipId") == normalized.membershipId ||
          (
            seat.getString("productId") == normalized.productId &&
              seat.getString("tenantId") == normalized.tenantId
          )
      }
    if (index >= 0) seats[index] = incoming else seats.add(incoming)
    return Document()
      .append("_id", base.getObjectId("_id") ?: ObjectId())
      .append("externalId", normalized.externalId)
      .apply {
        (normalized.username ?: base.getString("username"))?.let { append("username", it) }
        (normalized.firstName ?: base.getString("firstName"))?.let { append("firstName", it) }
        (normalized.lastName ?: base.getString("lastName"))?.let { append("lastName", it) }
      }
      .append("seats", seats)
  }

  private fun readFlat(document: Document): Membership? {
    val membershipId = document.getString("membershipId") ?: return null
    val productId = document.getString("productId") ?: return null
    val tenantId = document.getString("tenantId") ?: return null
    return membership(
      document = document,
      seat = document,
      membershipId = membershipId,
      productId = productId,
      tenantId = tenantId,
    )
  }

  private fun readSeat(root: Document, seat: Document): Membership? {
    val membershipId = seat.getString("membershipId") ?: return null
    val productId = seat.getString("productId") ?: return null
    val tenantId = seat.getString("tenantId") ?: return null
    return membership(root, seat, membershipId, productId, tenantId)
  }

  private fun membership(
    document: Document,
    seat: Document,
    membershipId: String,
    productId: String,
    tenantId: String,
  ): Membership =
    Membership(
      membershipId = membershipId,
      productId = productId,
      tenantId = tenantId,
      roles = stringList(seat, "roles").toSet(),
      state = parseState(seat.getString("state") ?: document.getString("state") ?: MembershipState.ACTIVE.name),
      origin = parseOrigin(seat.getString("origin") ?: document.getString("origin")),
      securityIdentifiers = stringList(seat, "securityIdentifiers").toSet(),
      externalId = document.getString("externalId")?.trim().orEmpty(),
      username = document.getString("username") ?: seat.getString("username"),
      firstName = document.getString("firstName") ?: seat.getString("firstName"),
      lastName = document.getString("lastName") ?: seat.getString("lastName"),
      createdAt = readInstant(seat, "createdAt") ?: readInstant(document, "createdAt"),
      lastLoginAt = readInstant(seat, "lastLoginAt") ?: readInstant(document, "lastLoginAt"),
    ).normalized()

  private fun seatDocument(membership: Membership, current: List<Document>): Document {
    val previous =
      current.firstOrNull { it.getString("membershipId") == membership.membershipId }
        ?: current.firstOrNull {
          it.getString("productId") == membership.productId && it.getString("tenantId") == membership.tenantId
        }
    return Document()
      .append("membershipId", membership.membershipId)
      .append("productId", membership.productId)
      .append("tenantId", membership.tenantId)
      .append("roles", membership.roles.toList())
      .append("state", membership.state.name)
      .append("origin", membership.origin.name)
      .apply {
        val identifiers = membership.securityIdentifiers.ifEmpty { stringList(previous, "securityIdentifiers").toSet() }
        if (identifiers.isNotEmpty()) append("securityIdentifiers", identifiers.toList())
        val created = membership.createdAt ?: readInstant(previous, "createdAt")
        created?.let { append("createdAt", Date.from(it)) }
        val lastLogin = membership.lastLoginAt ?: readInstant(previous, "lastLoginAt")
        lastLogin?.let { append("lastLoginAt", Date.from(it)) }
      }
  }

  private fun seatDocuments(document: Document): List<Document> =
    (document.get("seats") as? List<*>)?.mapNotNull { it as? Document }.orEmpty()

  private fun stringList(document: Document?, field: String): List<String> {
    if (document == null) return emptyList()
    return (document.get(field) as? List<*>)?.mapNotNull { it as? String }.orEmpty()
  }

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

  private fun parseOrigin(raw: String?): MembershipOrigin =
    raw?.trim()?.takeIf { it.isNotEmpty() }?.let { MembershipOrigin.valueOf(it) } ?: MembershipOrigin.GRANTED
}
