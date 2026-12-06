package com.tisseria.iam.infra.secondary.inmemory

import com.tisseria.iam.domain.model.ActiveMembership
import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.domain.model.MembershipOrigin
import com.tisseria.iam.domain.model.MembershipState
import com.tisseria.iam.domain.model.ProductPermissionCatalog
import com.tisseria.iam.domain.model.ProductRole
import com.tisseria.iam.domain.model.RolePermission
import com.tisseria.iam.domain.model.TenantEntitlement
import com.tisseria.iam.domain.spi.EntitlementResolverSpi
import com.tisseria.iam.domain.spi.MembershipRepositorySpi
import com.tisseria.iam.domain.spi.PermissionCatalogSpi
import com.tisseria.iam.domain.spi.ProductRoleCatalogSpi
import com.tisseria.iam.domain.spi.RolePermissionResolverSpi
import com.tisseria.iam.domain.spi.RoleRepositorySpi
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression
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

  override fun listByProduct(productId: String): List<Membership> {
    if (unavailable) throw IllegalStateException("Membership store unavailable")
    val product = productId.trim().lowercase()
    return entries.values.map { it.membership }.filter { it.productId == product }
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

class InMemoryRolePermissionStore : RoleRepositorySpi {
  private val roles = ConcurrentHashMap<Key, ProductRole>()
  @Volatile var unavailable: Boolean = false

  override fun resolvePermissions(productId: String, roles: Set<String>): Set<String> =
    resolveGrants(productId, roles).mapTo(linkedSetOf()) { it.code }

  override fun resolveGrants(productId: String, roles: Set<String>): List<RolePermission> {
    if (unavailable) throw IllegalStateException("Role permission store unavailable")
    val product = productId.trim().lowercase()
    return roles.flatMap { role -> this.roles[Key(product, role.trim())]?.permissions.orEmpty() }
  }

  override fun knowsRole(productId: String, role: String): Boolean =
    roles.containsKey(Key(productId.trim().lowercase(), role.trim()))

  override fun principalRole(productId: String): String? {
    val product = productId.trim().lowercase()
    return roles.values.firstOrNull { it.productId == product && it.principal }?.code
  }

  override fun find(productId: String, code: String): ProductRole? =
    roles[Key(productId.trim().lowercase(), code.trim())]

  override fun list(productId: String): List<ProductRole> {
    val product = productId.trim().lowercase()
    return roles.values.filter { it.productId == product }.sortedBy { it.code }
  }

  override fun save(role: ProductRole) {
    val normalized = role.normalized()
    roles[Key(normalized.productId, normalized.code)] = normalized
  }

  fun put(productId: String, role: String, permissions: Set<String>, principal: Boolean = false) {
    save(
      ProductRole(
        productId = productId,
        code = role,
        name = role.trim(),
        description = "",
        permissions = permissions.map { RolePermission(code = it) },
        catalogVersion = "",
        principal = principal,
      ),
    )
  }

  fun clear() {
    roles.clear()
    unavailable = false
  }

  private data class Key(val productId: String, val role: String)
}

@Component
@ConditionalOnExpression("'\${tisseria.iam.catalog.base-url:}' == ''")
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
