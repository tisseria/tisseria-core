package com.tisseria.iam.infra.config

import com.tisseria.iam.application.workflow.HumanActingProduct
import com.tisseria.iam.application.workflow.ProductRoleService
import com.tisseria.iam.domain.api.ProductRoleApi
import com.tisseria.iam.domain.spi.AccessInvalidationOutboxSpi
import com.tisseria.iam.domain.spi.CatalogSnapshotSpi
import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi
import com.tisseria.iam.domain.spi.InvalidationIdGeneratorSpi
import com.tisseria.iam.domain.spi.MachineClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MembershipRepositorySpi
import com.tisseria.iam.domain.spi.MembershipUnitOfWorkSpi
import com.tisseria.iam.domain.spi.ProductIdentityMappingSpi
import com.tisseria.iam.domain.spi.RoleRepositorySpi
import java.time.Clock
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class ProductRoleConfig {

  @Bean
  fun productRoleApi(
    humanClients: HumanClientProductRegistrySpi,
    machineClients: MachineClientProductRegistrySpi,
    identities: ProductIdentityMappingSpi,
    roles: RoleRepositorySpi,
    memberships: MembershipRepositorySpi,
    catalog: CatalogSnapshotSpi,
    unitOfWork: MembershipUnitOfWorkSpi,
    invalidations: AccessInvalidationOutboxSpi,
    invalidationIds: InvalidationIdGeneratorSpi,
    clock: Clock,
    actingProduct: HumanActingProduct,
  ): ProductRoleApi =
    ProductRoleService(
      humanClients = humanClients,
      machineClients = machineClients,
      identities = identities,
      roles = roles,
      memberships = memberships,
      catalog = catalog,
      unitOfWork = unitOfWork,
      invalidations = invalidations,
      invalidationIds = invalidationIds,
      clock = clock,
      actingProduct = actingProduct,
    )
}
