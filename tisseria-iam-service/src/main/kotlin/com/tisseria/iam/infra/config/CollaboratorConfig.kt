package com.tisseria.iam.infra.config

import com.tisseria.iam.application.workflow.CollaboratorService
import com.tisseria.iam.application.workflow.HumanActingProduct
import com.tisseria.iam.domain.api.CollaboratorApi
import com.tisseria.iam.domain.api.ProductGrantApi
import com.tisseria.iam.domain.spi.CollaboratorInvitationPort
import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi
import com.tisseria.iam.domain.spi.HumanLoginClientRegistrySpi
import com.tisseria.iam.domain.spi.IdentityProviderPort
import com.tisseria.iam.domain.spi.MachineClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MembershipIdGeneratorSpi
import com.tisseria.iam.domain.spi.MembershipRepositorySpi
import com.tisseria.iam.domain.spi.MembershipUnitOfWorkSpi
import com.tisseria.iam.domain.spi.ProductIdentityMappingSpi
import com.tisseria.iam.domain.spi.ProductRoleCatalogSpi
import java.time.Clock
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class CollaboratorConfig {
  @Bean
  fun collaboratorApi(
    humanClients: HumanClientProductRegistrySpi,
    machineClients: MachineClientProductRegistrySpi,
    loginClients: HumanLoginClientRegistrySpi,
    identities: IdentityProviderPort,
    identityMappings: ProductIdentityMappingSpi,
    memberships: MembershipRepositorySpi,
    roles: ProductRoleCatalogSpi,
    membershipIds: MembershipIdGeneratorSpi,
    invitations: CollaboratorInvitationPort,
    productGrants: ProductGrantApi,
    unitOfWork: MembershipUnitOfWorkSpi,
    clock: Clock,
    actingProduct: HumanActingProduct,
  ): CollaboratorApi =
    CollaboratorService(
      humanClients,
      machineClients,
      loginClients,
      identities,
      identityMappings,
      memberships,
      roles,
      membershipIds,
      invitations,
      productGrants,
      unitOfWork,
      clock,
      actingProduct,
    )
}