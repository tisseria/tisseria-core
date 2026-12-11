package com.tisseria.iam.suite

import com.tisseria.iam.application.workflow.AccountAccessGuard
import com.tisseria.iam.application.workflow.ProductGrantService
import com.tisseria.iam.application.workflow.ResolveEffectiveAccessService
import com.tisseria.iam.domain.api.ProductGrant
import com.tisseria.iam.domain.api.ProductGrantKey
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.ActiveMembership
import com.tisseria.iam.domain.model.PermissionCommercialRule
import com.tisseria.iam.domain.model.ProductPermissionCatalog
import com.tisseria.iam.domain.model.UserTokenClaims
import com.tisseria.iam.domain.service.EffectiveAccessCalculator
import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MachineClientProductRegistrySpi
import com.tisseria.iam.domain.spi.ProductGrantStore
import com.tisseria.iam.domain.spi.StoredProductGrant
import com.tisseria.iam.infra.secondary.inmemory.InMemoryEntitlementStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryMembershipStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryPermissionCatalogStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryRolePermissionStore
import com.tisseria.iam.infra.secondary.session.InMemoryAccountSecurityStateStore
import java.time.Clock
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class ProductGrantTest {
  private val key = ProductGrantKey("tisseria", "person", "escalia")
  private val person = claims("person", "tisseria")
  private val platform = claims("platform-admin", "tisseria")
  private val scoped = claims("scoped-admin", "escalia")
  private val clock = Clock.systemUTC()
  private val memberships = InMemoryMembershipStore()
  private val catalog = InMemoryPermissionCatalogStore()
  private val roles = InMemoryRolePermissionStore()
  private val guard = AccountAccessGuard(InMemoryAccountSecurityStateStore())
  private val humans = object : HumanClientProductRegistrySpi {
    override fun productCodeForHumanClient(clientId: String) = clientId.takeIf { it in registeredHumanClientIds() }
    override fun humanClientIdForProduct(productCode: String) = productCodeForHumanClient(productCode)
    override fun registeredHumanClientIds() = setOf("tisseria", "escalia")
  }
  private val machines = object : MachineClientProductRegistrySpi {
    override fun productCodeForMachineClient(clientId: String) = if (clientId == "machine") "escalia" else null
    override fun machineClientIdForProduct(productCode: String) = if (productCode == "escalia") "machine" else null
    override fun registeredMachineClientIds() = setOf("machine")
  }
  private val store = object : ProductGrantStore {
    private val records = mutableMapOf<ProductGrantKey, StoredProductGrant>()
    override fun find(key: ProductGrantKey) = records[key]
    override fun replace(key: ProductGrantKey, expectedRevision: Long?, grant: ProductGrant): Boolean {
      if (records[key]?.revision != expectedRevision) return false
      records[key] = StoredProductGrant(grant, (expectedRevision ?: 0L) + 1)
      return true
    }
  }
  private val effective = ResolveEffectiveAccessService(
    humans, machines, memberships, roles, catalog, InMemoryEntitlementStore(), guard, EffectiveAccessCalculator(), clock,
  )
  private val service = ProductGrantService(store, memberships, humans, machines, catalog, effective, guard, clock, "authority")

  init {
    catalog.put(ProductPermissionCatalog("tisseria", rule(ProductGrantService.GLOBAL_MANAGE)))
    catalog.put(ProductPermissionCatalog("escalia", rule(ProductGrantService.TENANT_MANAGE)))
    roles.put("tisseria", "ADMIN", setOf(ProductGrantService.GLOBAL_MANAGE))
    roles.put("escalia", "ADMIN", setOf(ProductGrantService.TENANT_MANAGE))
    member("tisseria", "home", "person")
    member("tisseria", "authority", "platform-admin", setOf("ADMIN"))
    member("escalia", "a", "scoped-admin", setOf("ADMIN"))
    member("escalia", "b", "other")
  }

  @Test
  fun `explicit selection and global differ for future tenants and revoke synchronously`() {
    assertThat(service.allows(person, "escalia", "a")).isFalse()
    service.replace(platform, key, ProductGrant(tenantIds = setOf("a", "b")))
    member("escalia", "new", "other")
    assertThat(service.allows(person, "escalia", "a")).isTrue()
    assertThat(service.allows(person, "escalia", "new")).isFalse()
    assertThat(service.allows(person, "escalia", null)).isFalse()
    service.replace(platform, key, ProductGrant(productGlobal = true))
    assertThat(service.allows(person, "escalia", "new")).isTrue()
    assertThat(service.allows(person, "escalia", null)).isTrue()
    assertThat(service.allows(person, "escalia", "unknown")).isFalse()
    assertThat(assertThrows<IamException> { effective.resolveForHuman(person, "a") }.code)
      .isEqualTo(IamErrorCode.ACCESS_DENIED)
    service.replace(platform, key, ProductGrant())
    assertThat(service.allows(person, "escalia", "new")).isFalse()
  }

  @Test
  fun `scoped administrators cannot expand or erase grants outside their scope`() {
    assertThat(service.get(scoped, key)).isEqualTo(ProductGrant())
    service.replace(scoped, key, ProductGrant(tenantIds = setOf("a")))
    denied { service.replace(scoped, key, ProductGrant(tenantIds = setOf("a", "b"))) }
    denied { service.replace(scoped, key, ProductGrant(productGlobal = true)) }
    val outside = service.replace(platform, key, ProductGrant(tenantIds = setOf("b")))
    denied { service.replace(scoped, key, ProductGrant()) }
    assertThat(service.get(platform, key)).isEqualTo(outside)
    denied { service.allows(claims("person", "machine"), "escalia", "b") }
  }

  private fun denied(block: () -> Unit) {
    assertThat(assertThrows<IamException> { block() }.code).isEqualTo(IamErrorCode.ACCESS_DENIED)
  }

  private fun member(product: String, tenant: String, subject: String, roles: Set<String> = emptySet()) {
    memberships.put(ActiveMembership(product, tenant, "$product-$tenant-$subject", subject, roles))
  }

  private fun rule(permission: String) = mapOf(permission to PermissionCommercialRule(permission, emptySet()))
  private fun claims(subject: String, clientId: String) = UserTokenClaims(subject, null, null, null, "access", clientId)
}
