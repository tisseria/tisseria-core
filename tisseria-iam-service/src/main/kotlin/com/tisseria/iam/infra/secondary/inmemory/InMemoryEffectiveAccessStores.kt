package com.tisseria.iam.infra.secondary.inmemory

import com.tisseria.iam.domain.model.ActiveMembership
import com.tisseria.iam.domain.model.ProductPermissionCatalog
import com.tisseria.iam.domain.model.TenantEntitlement
import com.tisseria.iam.domain.spi.EntitlementResolverSpi
import com.tisseria.iam.domain.spi.MembershipResolverSpi
import com.tisseria.iam.domain.spi.PermissionCatalogSpi
import com.tisseria.iam.domain.spi.RolePermissionResolverSpi
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import org.springframework.stereotype.Component

@Component
class InMemoryMembershipStore : MembershipResolverSpi {
  private val entries = ConcurrentHashMap<Key, ActiveMembership>()
  @Volatile var unavailable: Boolean = false

  override fun findMembership(productId: String, tenantId: String, userId: String): ActiveMembership? {
    if (unavailable) throw IllegalStateException("Membership store unavailable")
    return entries[Key(productId.trim().lowercase(), tenantId.trim(), userId.trim())]
  }

  fun put(membership: ActiveMembership) {
    val normalized = membership.copy(productId = membership.productId.trim().lowercase())
    entries[Key(normalized.productId, normalized.tenantId.trim(), normalized.userId.trim())] = normalized
  }

  fun clear() {
    entries.clear()
    unavailable = false
  }

  private data class Key(val productId: String, val tenantId: String, val userId: String)
}

@Component
class InMemoryRolePermissionStore : RolePermissionResolverSpi {
  private val roleGrants = ConcurrentHashMap<Key, Set<String>>()
  @Volatile var unavailable: Boolean = false

  override fun resolvePermissions(productId: String, roles: Set<String>): Set<String> {
    if (unavailable) throw IllegalStateException("Role permission store unavailable")
    val normalizedProduct = productId.trim().lowercase()
    return roles.flatMapTo(linkedSetOf()) { role ->
      roleGrants[Key(normalizedProduct, role.trim())].orEmpty()
    }
  }

  fun put(productId: String, role: String, permissions: Set<String>) {
    roleGrants[Key(productId.trim().lowercase(), role.trim())] = permissions.toSet()
  }

  fun clear() {
    roleGrants.clear()
    unavailable = false
  }

  private data class Key(val productId: String, val role: String)
}

@Component
class InMemoryPermissionCatalogStore : PermissionCatalogSpi {
  private val catalogs = ConcurrentHashMap<String, ProductPermissionCatalog>()
  @Volatile var unavailable: Boolean = false

  override fun findCatalog(productId: String): ProductPermissionCatalog? {
    if (unavailable) throw IllegalStateException("Permission catalog store unavailable")
    return catalogs[productId.trim().lowercase()]
  }

  fun put(catalog: ProductPermissionCatalog) {
    val normalized = catalog.copy(productId = catalog.productId.trim().lowercase())
    catalogs[normalized.productId] = normalized
  }

  fun clear() {
    catalogs.clear()
    unavailable = false
  }
}

@Component
class InMemoryEntitlementStore : EntitlementResolverSpi {
  private val entitlementsByTenant = ConcurrentHashMap<Key, List<TenantEntitlement>>()
  @Volatile var unavailable: Boolean = false

  override fun findEntitlements(productId: String, tenantId: String, now: Instant): List<TenantEntitlement> {
    if (unavailable) throw IllegalStateException("Entitlement store unavailable")
    return entitlementsByTenant[Key(productId.trim().lowercase(), tenantId.trim())].orEmpty()
  }

  fun put(productId: String, tenantId: String, entitlements: List<TenantEntitlement>) {
    entitlementsByTenant[Key(productId.trim().lowercase(), tenantId.trim())] = entitlements.toList()
  }

  fun clear() {
    entitlementsByTenant.clear()
    unavailable = false
  }

  private data class Key(val productId: String, val tenantId: String)
}
