package com.tisseria.iam.infra.secondary.inmemory

import com.tisseria.iam.domain.model.ActiveMembership
import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.domain.model.MembershipOrigin
import com.tisseria.iam.domain.model.MembershipState
import com.tisseria.iam.domain.model.ProductPermissionCatalog
import com.tisseria.iam.domain.model.TenantEntitlement
import com.tisseria.iam.domain.spi.EntitlementResolverSpi
import com.tisseria.iam.domain.spi.MembershipRepositorySpi
import com.tisseria.iam.domain.spi.PermissionCatalogSpi
import com.tisseria.iam.domain.spi.ProductRoleCatalogSpi
import com.tisseria.iam.domain.spi.RolePermissionResolverSpi
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import org.springframework.stereotype.Component

class InMemoryMembershipStore : MembershipRepositorySpi {
  private val entries = ConcurrentHashMap<Key, Record>()
  @Volatile var unavailable: Boolean = false
  @Volatile var failNextSave: Boolean = false

  override fun findMembership(productId: String, tenantId: String, userId: String): ActiveMembership? {
    if (unavailable) throw IllegalStateException("Membership store unavailable")
    return entries[key(productId, tenantId, userId)]?.toProjection()
  }

  override fun find(productId: String, tenantId: String, userId: String): Membership? {
    if (unavailable) throw IllegalStateException("Membership store unavailable")
    return entries[key(productId, tenantId, userId)]?.membership
  }

  override fun listByTenant(productId: String, tenantId: String): List<Membership> {
    if (unavailable) throw IllegalStateException("Membership store unavailable")
    val product = productId.trim().lowercase()
    val tenant = tenantId.trim()
    return entries.values
      .map { it.membership }
      .filter { it.productId == product && it.tenantId == tenant }
  }

  override fun save(membership: Membership) {
    if (failNextSave) {
      failNextSave = false
      throw IllegalStateException("Membership store unavailable")
    }
    val normalized = membership.normalized()
    val key = key(normalized.productId, normalized.tenantId, normalized.userId)
    val previous = entries[key]
    entries[key] =
      Record(
        membership = normalized,
        userActive = previous?.userActive ?: true,
        tenantActive = previous?.tenantActive ?: true,
      )
  }

  fun put(membership: ActiveMembership) {
    val normalized = membership.copy(productId = membership.productId.trim().lowercase())
    val state = if (normalized.membershipActive) MembershipState.ACTIVE else MembershipState.SUSPENDED
    entries[key(normalized.productId, normalized.tenantId, normalized.userId)] =
      Record(
        membership =
          Membership(
            membershipId = normalized.membershipId.trim(),
            productId = normalized.productId,
            tenantId = normalized.tenantId.trim(),
            userId = normalized.userId.trim(),
            roles = normalized.roles,
            state = state,
            origin = MembershipOrigin.GRANTED,
            securityIdentifiers = normalized.securityIdentifiers,
          ).normalized(),
        userActive = normalized.userActive,
        tenantActive = normalized.tenantActive,
      )
  }

  fun clear() {
    entries.clear()
    unavailable = false
    failNextSave = false
  }

  private fun key(productId: String, tenantId: String, userId: String) =
    Key(productId.trim().lowercase(), tenantId.trim(), userId.trim())

  private data class Record(
    val membership: Membership,
    val userActive: Boolean,
    val tenantActive: Boolean,
  ) {
    fun toProjection(): ActiveMembership =
      ActiveMembership(
        productId = membership.productId,
        tenantId = membership.tenantId,
        userId = membership.userId,
        membershipId = membership.membershipId,
        roles = membership.roles,
        userActive = userActive,
        tenantActive = tenantActive,
        membershipActive = membership.state == MembershipState.ACTIVE,
        securityIdentifiers = membership.securityIdentifiers,
      )
  }

  private data class Key(val productId: String, val tenantId: String, val userId: String)
}

@Component
class InMemoryRolePermissionStore : RolePermissionResolverSpi, ProductRoleCatalogSpi {
  private val roleGrants = ConcurrentHashMap<Key, Set<String>>()
  private val principalByProduct = ConcurrentHashMap<String, String>()
  @Volatile var unavailable: Boolean = false

  override fun resolvePermissions(productId: String, roles: Set<String>): Set<String> {
    if (unavailable) throw IllegalStateException("Role permission store unavailable")
    val normalizedProduct = productId.trim().lowercase()
    return roles.flatMapTo(linkedSetOf()) { role ->
      roleGrants[Key(normalizedProduct, role.trim())].orEmpty()
    }
  }

  override fun knowsRole(productId: String, role: String): Boolean =
    roleGrants.containsKey(Key(productId.trim().lowercase(), role.trim()))

  override fun principalRole(productId: String): String? =
    principalByProduct[productId.trim().lowercase()]

  fun put(productId: String, role: String, permissions: Set<String>, principal: Boolean = false) {
    val product = productId.trim().lowercase()
    val normalizedRole = role.trim()
    roleGrants[Key(product, normalizedRole)] = permissions.toSet()
    if (principal) {
      principalByProduct[product] = normalizedRole
    }
  }

  fun clear() {
    roleGrants.clear()
    principalByProduct.clear()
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
