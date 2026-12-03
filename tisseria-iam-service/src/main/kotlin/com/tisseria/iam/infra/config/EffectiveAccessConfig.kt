package com.tisseria.iam.infra.config

import com.tisseria.iam.application.workflow.AccountAccessGuard
import com.tisseria.iam.application.workflow.ResolveEffectiveAccessService
import com.tisseria.iam.domain.api.ResolveEffectiveAccessApi
import com.tisseria.iam.domain.service.EffectiveAccessCalculator
import com.tisseria.iam.domain.spi.EntitlementResolverSpi
import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MachineClientProductRegistrySpi
import com.tisseria.iam.domain.spi.LocalHumanAccessProvisioner
import com.tisseria.iam.domain.spi.MembershipResolverSpi
import com.tisseria.iam.domain.spi.PermissionCatalogSpi
import com.tisseria.iam.domain.spi.ProductIdentityMappingSpi
import com.tisseria.iam.domain.spi.RolePermissionResolverSpi
import java.time.Clock
import org.springframework.beans.factory.ObjectProvider
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
@EnableConfigurationProperties(EffectiveAccessProperties::class, LocalEffectiveAccessProperties::class)
class EffectiveAccessConfig {

  @Bean
  fun effectiveAccessCalculator(): EffectiveAccessCalculator = EffectiveAccessCalculator()

  @Bean
  fun resolveEffectiveAccessApi(
    humanClientRegistry: HumanClientProductRegistrySpi,
    machineClientRegistry: MachineClientProductRegistrySpi,
    identityMappings: ProductIdentityMappingSpi,
    memberships: MembershipResolverSpi,
    rolePermissions: RolePermissionResolverSpi,
    catalog: PermissionCatalogSpi,
    entitlements: EntitlementResolverSpi,
    accessGuard: AccountAccessGuard,
    calculator: EffectiveAccessCalculator,
    clock: Clock,
    properties: EffectiveAccessProperties,
    localHumanAccessProvisioner: ObjectProvider<LocalHumanAccessProvisioner>,
  ): ResolveEffectiveAccessApi =
    ResolveEffectiveAccessService(
      humanClientRegistry = humanClientRegistry,
      machineClientRegistry = machineClientRegistry,
      identityMappings = identityMappings,
      memberships = memberships,
      rolePermissions = rolePermissions,
      catalog = catalog,
      entitlements = entitlements,
      accessGuard = accessGuard,
      calculator = calculator,
      clock = clock,
      defaultTtl = properties.defaultTtl,
      requiredMachineScope = properties.requiredMachineScope,
      localHumanAccessProvisioner = localHumanAccessProvisioner.ifAvailable,
    )
}
