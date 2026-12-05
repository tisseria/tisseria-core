package com.tisseria.iam.infra.config

import com.tisseria.iam.domain.model.ProductPermissionCatalog
import com.tisseria.iam.domain.validator.MembershipRules
import com.tisseria.iam.infra.security.MembershipPermissions
import com.tisseria.iam.infra.secondary.inmemory.InMemoryPermissionCatalogStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryRolePermissionStore
import org.slf4j.LoggerFactory
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.context.annotation.Profile
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component

@Component
@Profile("local")
class LocalEffectiveAccessDemoSeeder(
  private val properties: LocalEffectiveAccessProperties,
  private val catalogStore: InMemoryPermissionCatalogStore,
  private val rolePermissionStore: InMemoryRolePermissionStore,
) {

  @EventListener(ApplicationReadyEvent::class)
  fun seedDemoCatalogAndRoles() {
    val productId = "tisseria"
    catalogStore.put(
      ProductPermissionCatalog(
        productId = productId,
        rulesByPermission = emptyMap(),
      ),
    )
    rolePermissionStore.put(
      productId = productId,
      role = properties.demoRole,
      permissions = properties.demoPermissions.toSet(),
    )
    rolePermissionStore.put(
      productId = productId,
      role = MembershipRules.PRINCIPAL,
      permissions = MembershipPermissions.ALL,
      principal = true,
    )
    log.info(
      "iam.local.effective_access_seeded product={} tenant={} role={} permissions={}",
      productId,
      properties.demoTenantId,
      properties.demoRole,
      properties.demoPermissions.size,
    )
  }

  companion object {
    private val log = LoggerFactory.getLogger(LocalEffectiveAccessDemoSeeder::class.java)
  }
}