package com.tisseria.iam.infra.config

import com.tisseria.iam.application.workflow.OwnerPermissionReconciliationService
import com.tisseria.iam.domain.spi.RoleRepositorySpi
import com.tisseria.iam.infra.primary.messaging.CatalogPermissionUpdatedConsumer
import com.tisseria.iam.infra.secondary.catalog.HttpCatalogSnapshot
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Profile

@Configuration
@ConditionalOnBean(HttpCatalogSnapshot::class)
class OwnerReconciliationConfig {

  @Bean
  fun ownerPermissionReconciliation(
    catalog: HttpCatalogSnapshot,
    roles: RoleRepositorySpi,
  ): OwnerPermissionReconciliationService =
    OwnerPermissionReconciliationService(snapshots = catalog::snapshots, roles = roles)

  @Bean(destroyMethod = "close")
  @Profile("local")
  @ConditionalOnExpression("'\${tisseria.iam.catalog-events.bootstrap-servers:}' != ''")
  fun catalogPermissionUpdatedConsumer(
    reconciliation: OwnerPermissionReconciliationService,
    @Value("\${tisseria.iam.catalog-events.bootstrap-servers}") bootstrapServers: String,
    @Value("\${tisseria.iam.catalog-events.topic:tisseria.local.catalog.events}") topic: String,
  ): CatalogPermissionUpdatedConsumer =
    CatalogPermissionUpdatedConsumer(bootstrapServers, topic, reconciliation).also { it.start() }
}
