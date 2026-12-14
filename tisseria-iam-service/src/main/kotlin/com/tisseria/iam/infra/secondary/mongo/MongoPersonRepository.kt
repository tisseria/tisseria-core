package com.tisseria.iam.infra.secondary.mongo

import com.mongodb.client.MongoClient
import com.mongodb.client.MongoCollection
import com.mongodb.client.model.Filters
import com.mongodb.client.model.IndexOptions
import com.mongodb.client.model.Indexes
import com.mongodb.client.model.ReplaceOptions
import com.tisseria.iam.domain.model.Person
import com.tisseria.iam.domain.spi.PersonRepositorySpi
import org.bson.Document
import org.bson.types.ObjectId

class MongoPersonRepository(
  private val client: MongoClient,
  private val databaseName: String,
) : PersonRepositorySpi {
  init {
    collection().createIndex(Indexes.ascending("externalId"), IndexOptions().unique(true))
  }

  override fun findByExternalId(externalId: String): Person? {
    val subject = externalId.trim()
    if (subject.isEmpty()) return null
    val document = collection().find(Filters.eq("externalId", subject)).first() ?: return null
    return toPerson(document)
  }

  override fun save(person: Person) {
    val normalized = person.normalized()
    if (normalized.externalId.isEmpty()) return
    val existing = collection().find(Filters.eq("externalId", normalized.externalId)).first()
    val document = personDocument(normalized, existing?.getObjectId("_id") ?: ObjectId())
    collection().replaceOne(Filters.eq("_id", document.getObjectId("_id")), document, ReplaceOptions().upsert(true))
  }

  /**
   * One person per externalId. Existing rows keep `phoneVerified` unset.
   * A later seat only fills blanks; it does not replace a name or a phone already stored.
   */
  fun migrateFromMemberships() {
    memberships().find().forEach { document ->
      val externalId = document.getString("externalId")?.trim().orEmpty()
      if (externalId.isEmpty()) return@forEach
      val incoming =
        Person(
          externalId = externalId,
          username = document.getString("username"),
          firstName = document.getString("firstName"),
          lastName = document.getString("lastName"),
          email = document.getString("email"),
          phoneNumber = document.getString("phoneNumber"),
          phoneVerified = null,
        ).normalized()
      val current = findByExternalId(externalId)
      save(if (current == null) incoming else current.fillBlanks(incoming))
    }
  }

  private fun collection(): MongoCollection<Document> =
    client.getDatabase(databaseName).getCollection(COLLECTION)

  private fun memberships(): MongoCollection<Document> =
    client.getDatabase(databaseName).getCollection(MongoMembershipRepository.COLLECTION)

  private fun personDocument(person: Person, id: ObjectId): Document =
    Document()
      .append("_id", id)
      .append("externalId", person.externalId)
      .apply {
        person.username?.let { append("username", it) }
        person.firstName?.let { append("firstName", it) }
        person.lastName?.let { append("lastName", it) }
        person.email?.let { append("email", it) }
        person.phoneNumber?.let { append("phoneNumber", it) }
        person.phoneVerified?.let { append("phoneVerified", it) }
      }

  private fun toPerson(document: Document): Person =
    Person(
      externalId = document.getString("externalId").orEmpty(),
      username = document.getString("username"),
      firstName = document.getString("firstName"),
      lastName = document.getString("lastName"),
      email = document.getString("email"),
      phoneNumber = document.getString("phoneNumber"),
      phoneVerified = document.get("phoneVerified") as? Boolean,
    ).normalized()

  companion object {
    const val COLLECTION: String = "persons"
  }
}

private fun Person.fillBlanks(incoming: Person): Person =
  copy(
    username = username ?: incoming.username,
    firstName = firstName ?: incoming.firstName,
    lastName = lastName ?: incoming.lastName,
    email = email ?: incoming.email,
    phoneNumber = phoneNumber ?: incoming.phoneNumber,
    phoneVerified = phoneVerified ?: incoming.phoneVerified,
  )
