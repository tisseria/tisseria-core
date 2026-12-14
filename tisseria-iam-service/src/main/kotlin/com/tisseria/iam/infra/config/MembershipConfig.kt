package com.tisseria.iam.infra.config

import com.tisseria.iam.application.workflow.HumanActingProduct
import com.tisseria.iam.application.workflow.MembershipService
import com.tisseria.iam.domain.api.MembershipApi
import com.tisseria.iam.domain.spi.AccessInvalidationOutboxSpi
import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi
import com.tisseria.iam.domain.spi.InvalidationIdGeneratorSpi
import com.tisseria.iam.domain.spi.MachineClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MembershipIdGeneratorSpi
import com.tisseria.iam.domain.spi.MembershipRepositorySpi
import com.tisseria.iam.domain.spi.MembershipUnitOfWorkSpi
import com.tisseria.iam.domain.spi.PersonRepositorySpi
import com.tisseria.iam.domain.spi.ProductIdentityMappingSpi
import com.tisseria.iam.domain.spi.ProductRoleCatalogSpi
import com.tisseria.iam.infra.secondary.id.SecureRandomPublicCodeGenerator
import java.time.Clock
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class MembershipConfig {

  @Bean
  fun membershipIdGenerator(): MembershipIdGeneratorSpi {
    val codes = SecureRandomPublicCodeGenerator()
    return MembershipIdGeneratorSpi { codes.nextMembershipId() }
  }

  @Bean
  fun membershipApi(
    humanClients: HumanClientProductRegistrySpi,
    machineClients: MachineClientProductRegistrySpi,
    identities: ProductIdentityMappingSpi,
    memberships: MembershipRepositorySpi,
    roles: ProductRoleCatalogSpi,
    ids: MembershipIdGeneratorSpi,
    unitOfWork: MembershipUnitOfWorkSpi,
    invalidations: AccessInvalidationOutboxSpi,
    invalidationIds: InvalidationIdGeneratorSpi,
    clock: Clock,
    persons: PersonRepositorySpi,
    actingProduct: HumanActingProduct,
  ): MembershipApi =
    MembershipService(
      humanClients = humanClients,
      machineClients = machineClients,
      identities = identities,
      memberships = memberships,
      roles = roles,
      ids = ids,
      unitOfWork = unitOfWork,
      invalidations = invalidations,
      invalidationIds = invalidationIds,
      clock = clock,
      persons = persons,
      actingProduct = actingProduct,
    )
}
