package com.tisseria.iam.infra.config

import com.mongodb.client.MongoClient
import com.tisseria.iam.application.workflow.AccountAccessGuard
import com.tisseria.iam.application.workflow.HumanActingProduct
import com.tisseria.iam.application.workflow.CollaboratorProductAccessService
import com.tisseria.iam.application.workflow.ProductGrantService
import com.tisseria.iam.domain.api.CollaboratorProductAccessApi
import com.tisseria.iam.domain.api.ProductGrant
import com.tisseria.iam.domain.api.ProductGrantApi
import com.tisseria.iam.domain.api.ProductGrantKey
import com.tisseria.iam.domain.api.ResolveEffectiveAccessApi
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.spi.AccessInvalidationOutboxSpi
import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi
import com.tisseria.iam.domain.spi.InvalidationIdGeneratorSpi
import com.tisseria.iam.domain.spi.MachineClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MembershipIdGeneratorSpi
import com.tisseria.iam.domain.spi.MembershipRepositorySpi
import com.tisseria.iam.domain.spi.MembershipUnitOfWorkSpi
import com.tisseria.iam.domain.spi.PermissionCatalogSpi
import com.tisseria.iam.domain.spi.ProductGrantStore
import com.tisseria.iam.domain.spi.RoleRepositorySpi
import com.tisseria.iam.infra.secondary.mongo.MongoProductGrantStore
import java.time.Clock
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class ProductGrantConfig {
  @Bean
  @ConditionalOnExpression("'\${tisseria.iam.mongodb.uri:}' != ''")
  fun mongoProductGrantStore(
    client: MongoClient,
    @Value("\${tisseria.iam.mongodb.database:tisseria-iam}") database: String,
  ): ProductGrantStore = MongoProductGrantStore(client, database)

  @Bean
  @ConditionalOnExpression("'\${tisseria.iam.mongodb.uri:}' == ''")
  fun unconfiguredProductGrantStore(): ProductGrantStore = object : ProductGrantStore {
    override fun find(key: ProductGrantKey): Nothing = unavailable()
    override fun replace(key: ProductGrantKey, expectedRevision: Long?, grant: ProductGrant): Nothing = unavailable()
    private fun unavailable(): Nothing =
      throw IamException(IamErrorCode.ACCESS_CONTEXT_UNAVAILABLE, "Durable product grant storage is not configured")
  }

  @Bean
  fun productGrantApi(
    store: ProductGrantStore,
    memberships: MembershipRepositorySpi,
    humans: HumanClientProductRegistrySpi,
    machines: MachineClientProductRegistrySpi,
    catalog: PermissionCatalogSpi,
    effectiveAccess: ResolveEffectiveAccessApi,
    accessGuard: AccountAccessGuard,
    clock: Clock,
    @Value("\${tisseria.iam.product-grants.platform-authority-tenant:}") platformAuthorityTenant: String,
    actingProduct: HumanActingProduct,
  ): ProductGrantApi = ProductGrantService(
    store, memberships, humans, machines, catalog, effectiveAccess, accessGuard, clock,
    platformAuthorityTenant.trim().takeIf { it.isNotEmpty() },
    actingProduct,
  )

  @Bean
  fun collaboratorProductAccessApi(
    store: ProductGrantStore,
    productGrants: ProductGrantApi,
    memberships: MembershipRepositorySpi,
    roles: RoleRepositorySpi,
    catalog: PermissionCatalogSpi,
    humans: HumanClientProductRegistrySpi,
    machines: MachineClientProductRegistrySpi,
    effectiveAccess: ResolveEffectiveAccessApi,
    accessGuard: AccountAccessGuard,
    membershipIds: MembershipIdGeneratorSpi,
    unitOfWork: MembershipUnitOfWorkSpi,
    invalidations: AccessInvalidationOutboxSpi,
    invalidationIds: InvalidationIdGeneratorSpi,
    clock: Clock,
    @Value("\${tisseria.iam.product-grants.platform-authority-tenant:}") platformAuthorityTenant: String,
    actingProduct: HumanActingProduct,
  ): CollaboratorProductAccessApi =
    CollaboratorProductAccessService(
      grantStore = store,
      productGrants = productGrants,
      memberships = memberships,
      roles = roles,
      catalog = catalog,
      humans = humans,
      machines = machines,
      effectiveAccess = effectiveAccess,
      accessGuard = accessGuard,
      membershipIds = membershipIds,
      unitOfWork = unitOfWork,
      invalidations = invalidations,
      invalidationIds = invalidationIds,
      clock = clock,
      platformAuthorityTenant = platformAuthorityTenant.trim().takeIf { it.isNotEmpty() },
      actingProduct = actingProduct,
    )
}
