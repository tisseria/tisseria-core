package com.tisseria.securitycatalog.infra.secondary.mongo

import com.mongodb.client.MongoClient
import com.mongodb.client.MongoClients
import java.util.UUID
import org.bson.Document
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression
import org.springframework.stereotype.Component

@Component
@ConditionalOnExpression("'\${tisseria.catalog.outbox.uri:}' != ''")
class CatalogPermissionOutbox(
    @Value("\${tisseria.catalog.outbox.uri}") uri: String,
    @Value("\${tisseria.catalog.outbox.database:security-catalog}") private val databaseName: String,
    @Value("\${tisseria.catalog.outbox.collection:outbox}") private val collectionName: String,
) : ApplicationRunner, AutoCloseable {
    private val client: MongoClient = MongoClients.create(uri)

    override fun run(args: ApplicationArguments) {
        try {
            val id = UUID.randomUUID().toString()
            client.getDatabase(databaseName).getCollection(collectionName).insertOne(
                Document("_id", id)
                    .append("eventType", EVENT_TYPE)
                    .append("payload", "")
                    .append("publishedAt", null),
            )
            log.info("catalog.outbox.signaled eventType={} id={}", EVENT_TYPE, id)
        } catch (exception: Exception) {
            log.warn("catalog.outbox.signal_skipped reason={}", exception.javaClass.simpleName)
        }
    }

    override fun close() {
        client.close()
    }

    companion object {
        const val EVENT_TYPE: String = "CatalogPermissionUpdated"
        private val log = LoggerFactory.getLogger(CatalogPermissionOutbox::class.java)
    }
}
