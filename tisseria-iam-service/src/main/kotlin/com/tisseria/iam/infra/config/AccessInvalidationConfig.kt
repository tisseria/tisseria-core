package com.tisseria.iam.infra.config

import com.mongodb.client.MongoClient
import com.mongodb.client.MongoClients
import com.tisseria.iam.domain.spi.InvalidationIdGeneratorSpi
import com.tisseria.iam.domain.spi.MembershipRepositorySpi
import com.tisseria.iam.domain.spi.MembershipUnitOfWorkSpi
import com.tisseria.iam.domain.spi.PersonRepositorySpi
import com.tisseria.iam.infra.secondary.catalog.HttpCatalogSnapshot
import com.tisseria.iam.infra.secondary.inmemory.DirectMembershipUnitOfWork
import com.tisseria.iam.infra.secondary.inmemory.InMemoryAccessInvalidationOutbox
import com.tisseria.iam.infra.secondary.inmemory.InMemoryCatalogSnapshotStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryMembershipStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryPersonStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryRolePermissionStore
import com.tisseria.iam.infra.secondary.mongo.MongoAccessInvalidationOutbox
import com.tisseria.iam.infra.secondary.mongo.MongoMembershipRepository
import com.tisseria.iam.infra.secondary.mongo.MongoMembershipUnitOfWork
import com.tisseria.iam.infra.secondary.mongo.MongoPersonRepository
import com.tisseria.iam.infra.secondary.mongo.MongoProductRoleRepository
import com.tisseria.iam.infra.secondary.profile.PersonAwareMembershipRepository
import org.springframework.beans.factory.ObjectProvider
import org.springframework.web.client.RestClient
import tools.jackson.databind.ObjectMapper
import java.util.UUID
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.DependsOn
import org.springframework.context.annotation.Primary

@Configuration
class AccessInvalidationConfig {

  @Bean
  fun invalidationIdGenerator(): InvalidationIdGeneratorSpi =
    InvalidationIdGeneratorSpi { "inv-${UUID.randomUUID()}" }

  @Bean
  fun inMemoryCatalogSnapshotStore(): InMemoryCatalogSnapshotStore = InMemoryCatalogSnapshotStore()

  @Bean
  @Primary
  @ConditionalOnExpression("'\${tisseria.iam.catalog.base-url:}' != ''")
  fun httpCatalogSnapshot(
    objectMapper: ObjectMapper,
    restClientBuilder: RestClient.Builder,
    @Value("\${tisseria.iam.catalog.base-url}") baseUrl: String,
  ): HttpCatalogSnapshot =
    HttpCatalogSnapshot(
      restClientBuilder.clone().baseUrl(baseUrl.trim().trimEnd('/')).build(),
      objectMapper,
    )

  @Bean
  @ConditionalOnExpression("'\${tisseria.iam.mongodb.uri:}' == ''")
  fun inMemoryRolePermissionStore(): InMemoryRolePermissionStore = InMemoryRolePermissionStore()

  @Bean
  @ConditionalOnExpression("'\${tisseria.iam.mongodb.uri:}' == ''")
  fun inMemoryMembershipStore(): InMemoryMembershipStore = InMemoryMembershipStore()

  @Bean
  @ConditionalOnExpression("'\${tisseria.iam.mongodb.uri:}' == ''")
  fun inMemoryAccessInvalidationOutbox(): InMemoryAccessInvalidationOutbox = InMemoryAccessInvalidationOutbox()

  @Bean
  @ConditionalOnExpression("'\${tisseria.iam.mongodb.uri:}' == ''")
  fun directMembershipUnitOfWork(): MembershipUnitOfWorkSpi = DirectMembershipUnitOfWork()

  @Bean(destroyMethod = "close")
  @ConditionalOnExpression("'\${tisseria.iam.mongodb.uri:}' != ''")
  fun mongoClient(@Value("\${tisseria.iam.mongodb.uri}") uri: String): MongoClient = MongoClients.create(uri)

  @Bean
  @ConditionalOnExpression("'\${tisseria.iam.mongodb.uri:}' != ''")
  fun mongoMembershipRepository(
    client: MongoClient,
    @Value("\${tisseria.iam.mongodb.database:tisseria-iam}") database: String,
  ): MongoMembershipRepository = MongoMembershipRepository(client, database)

  @Bean
  @Primary
  @ConditionalOnExpression("'\${tisseria.iam.mongodb.uri:}' != ''")
  fun mongoAccessInvalidationOutbox(
    client: MongoClient,
    @Value("\${tisseria.iam.mongodb.database:tisseria-iam}") database: String,
  ): MongoAccessInvalidationOutbox = MongoAccessInvalidationOutbox(client, database)

  @Bean
  @Primary
  @ConditionalOnExpression("'\${tisseria.iam.mongodb.uri:}' != ''")
  fun mongoMembershipUnitOfWork(client: MongoClient): MembershipUnitOfWorkSpi = MongoMembershipUnitOfWork(client)

  @Bean
  @Primary
  @ConditionalOnExpression("'\${tisseria.iam.mongodb.uri:}' != ''")
  fun mongoProductRoleRepository(
    client: MongoClient,
    @Value("\${tisseria.iam.mongodb.database:tisseria-iam}") database: String,
  ): MongoProductRoleRepository = MongoProductRoleRepository(client, database).also { it.migrateLegacyRoleIds() }

  @Bean
  @DependsOn("mongoMembershipRepository")
  @ConditionalOnExpression("'\${tisseria.iam.mongodb.uri:}' != ''")
  fun mongoPersonRepository(
    client: MongoClient,
    @Value("\${tisseria.iam.mongodb.database:tisseria-iam}") database: String,
  ): MongoPersonRepository = MongoPersonRepository(client, database).also { it.migrateFromMemberships() }

  @Bean
  @ConditionalOnExpression("'\${tisseria.iam.mongodb.uri:}' == ''")
  fun inMemoryPersonStore(): InMemoryPersonStore = InMemoryPersonStore()

  @Bean
  @Primary
  fun membershipRepository(
    mongo: ObjectProvider<MongoMembershipRepository>,
    memory: ObjectProvider<InMemoryMembershipStore>,
    persons: PersonRepositorySpi,
  ): MembershipRepositorySpi {
    val delegate = mongo.ifAvailable ?: memory.ifAvailable ?: error("No membership store")
    return PersonAwareMembershipRepository(delegate, persons)
  }
}
