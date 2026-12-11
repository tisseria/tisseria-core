package com.tisseria.iam.infra.config

import com.tisseria.iam.application.workflow.AccountProvisioningService
import com.tisseria.iam.domain.api.AccountProvisioningApi
import com.tisseria.iam.domain.spi.AccountIdGeneratorSpi
import com.tisseria.iam.domain.spi.AccountReferenceStoreSpi
import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi
import com.tisseria.iam.domain.spi.HumanLoginClientRegistrySpi
import com.tisseria.iam.domain.spi.IdentityProviderPort
import com.tisseria.iam.domain.spi.MachineClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MembershipIdGeneratorSpi
import com.tisseria.iam.domain.spi.MembershipRepositorySpi
import com.tisseria.iam.domain.spi.ProductIdentityMappingSpi
import com.tisseria.iam.domain.spi.ProductRoleCatalogSpi
import com.tisseria.iam.infra.secondary.id.SecureRandomPublicCodeGenerator
import java.util.UUID
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class AccountProvisioningConfig {

  @Bean
  fun accountIdGenerator(): AccountIdGeneratorSpi {
    val codes = SecureRandomPublicCodeGenerator()
    return object : AccountIdGeneratorSpi {
      override fun nextUserId(): String = "usr-${UUID.randomUUID()}"

      override fun nextTenantId(): String = codes.nextTenantId()
    }
  }

  @Bean
  fun accountProvisioningApi(
    humanClients: HumanClientProductRegistrySpi,
    machineClients: MachineClientProductRegistrySpi,
    loginClients: HumanLoginClientRegistrySpi,
    identities: IdentityProviderPort,
    identityMappings: ProductIdentityMappingSpi,
    memberships: MembershipRepositorySpi,
    roles: ProductRoleCatalogSpi,
    references: AccountReferenceStoreSpi,
    accountIds: AccountIdGeneratorSpi,
    membershipIds: MembershipIdGeneratorSpi,
  ): AccountProvisioningApi =
    AccountProvisioningService(
      humanClients = humanClients,
      machineClients = machineClients,
      loginClients = loginClients,
      identities = identities,
      identityMappings = identityMappings,
      memberships = memberships,
      roles = roles,
      references = references,
      accountIds = accountIds,
      membershipIds = membershipIds,
    )
}
