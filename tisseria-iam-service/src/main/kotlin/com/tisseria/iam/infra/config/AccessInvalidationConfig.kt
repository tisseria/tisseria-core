package com.tisseria.iam.infra.config

import com.mongodb.client.MongoClient
import com.mongodb.client.MongoClients
import com.tisseria.iam.domain.spi.InvalidationIdGeneratorSpi
import com.tisseria.iam.domain.spi.MembershipUnitOfWorkSpi
import com.tisseria.iam.infra.secondary.inmemory.DirectMembershipUnitOfWork
import com.tisseria.iam.infra.secondary.inmemory.InMemoryAccessInvalidationOutbox
import com.tisseria.iam.infra.secondary.inmemory.InMemoryMembershipStore
import com.tisseria.iam.infra.secondary.mongo.MongoAccessInvalidationOutbox
import com.tisseria.iam.infra.secondary.mongo.MongoMembershipRepository
import com.tisseria.iam.infra.secondary.mongo.MongoMembershipUnitOfWork
import java.util.UUID
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Primary

@Configuration
class AccessInvalidationConfig {

  @Bean
  fun invalidationIdGenerator(): InvalidationIdGeneratorSpi =
    InvalidationIdGeneratorSpi { "inv-${UUID.randomUUID()}" }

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
  @Primary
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
}
