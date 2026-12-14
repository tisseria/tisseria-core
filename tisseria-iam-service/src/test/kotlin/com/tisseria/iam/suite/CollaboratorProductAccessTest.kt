package com.tisseria.iam.suite

import com.tisseria.iam.application.workflow.AccountAccessGuard
import com.tisseria.iam.application.workflow.CollaboratorProductAccessService
import com.tisseria.iam.application.workflow.HumanActingProduct
import com.tisseria.iam.application.workflow.ProductGrantService
import com.tisseria.iam.application.workflow.ResolveEffectiveAccessService
import com.tisseria.iam.domain.api.ProductGrant
import com.tisseria.iam.domain.api.ProductGrantKey
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.AccessContextInvalidated
import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.domain.model.MembershipOrigin
import com.tisseria.iam.domain.model.MembershipState
import com.tisseria.iam.domain.model.PermissionCommercialRule
import com.tisseria.iam.domain.model.ProductPermissionCatalog
import com.tisseria.iam.domain.model.ProductRole
import com.tisseria.iam.domain.model.RolePermission
import com.tisseria.iam.domain.model.UserTokenClaims
import com.tisseria.iam.domain.service.EffectiveAccessCalculator
import com.tisseria.iam.domain.spi.AccessInvalidationOutboxSpi
import com.tisseria.iam.domain.spi.ActingProductRequestSpi
import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi
import com.tisseria.iam.domain.spi.InvalidationIdGeneratorSpi
import com.tisseria.iam.domain.spi.MachineClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MembershipIdGeneratorSpi
import com.tisseria.iam.domain.spi.MembershipUnitOfWorkSpi
import com.tisseria.iam.domain.spi.ProductGrantStore
import com.tisseria.iam.domain.spi.StoredProductGrant
import com.tisseria.iam.infra.secondary.inmemory.InMemoryEntitlementStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryMembershipStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryPermissionCatalogStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryRolePermissionStore
import com.tisseria.iam.infra.secondary.session.InMemoryAccountSecurityStateStore
import java.time.Clock
import java.util.concurrent.atomic.AtomicInteger
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class CollaboratorProductAccessTest {
  private val admin = claims("platform-admin", "tisseria")
  private val clock = Clock.systemUTC()
  private val memberships = InMemoryMembershipStore()
  private val catalog = InMemoryPermissionCatalogStore()
  private val roles = InMemoryRolePermissionStore()
  private val guard = AccountAccessGuard(InMemoryAccountSecurityStateStore())
  private val humans = object : HumanClientProductRegistrySpi {
    override fun productCodeForHumanClient(clientId: String) = clientId.takeIf { it in registeredHumanClientIds() }
    override fun humanClientIdForProduct(productCode: String) = productCodeForHumanClient(productCode)
    override fun registeredHumanClientIds() = setOf("tisseria", "escalia", "docflow")
  }
  private val machines = object : MachineClientProductRegistrySpi {
    override fun productCodeForMachineClient(clientId: String) = null
    override fun machineClientIdForProduct(productCode: String) = null
    override fun registeredMachineClientIds() = emptySet<String>()
  }
  private val grantStore = object : ProductGrantStore {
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
  private val productGrants = ProductGrantService(grantStore, memberships, humans, machines, catalog, effective, guard, clock, "local")
  private val invalidationEvents = mutableListOf<AccessContextInvalidated>()
  private val outbox = object : AccessInvalidationOutboxSpi {
    override fun append(event: AccessContextInvalidated) { invalidationEvents += event }
  }
  private val unitOfWork = object : MembershipUnitOfWorkSpi {
    override fun <T> write(action: () -> T): T = action()
  }
  private val idSeq = AtomicInteger(10)
  private val invSeq = AtomicInteger(1)
  private var requestedProduct: String? = null
  private val service = CollaboratorProductAccessService(
    grantStore = grantStore,
    productGrants = productGrants,
    memberships = memberships,
    roles = roles,
    catalog = catalog,
    humans = humans,
    machines = machines,
    effectiveAccess = effective,
    accessGuard = guard,
    membershipIds = MembershipIdGeneratorSpi { "mem-${idSeq.incrementAndGet()}" },
    unitOfWork = unitOfWork,
    invalidations = outbox,
    invalidationIds = InvalidationIdGeneratorSpi { "inv-${invSeq.incrementAndGet()}" },
    clock = clock,
    platformAuthorityTenant = "local",
    actingProduct = HumanActingProduct(
      humans,
      machines,
      memberships,
      ActingProductRequestSpi { requestedProduct },
    ),
  )

  init {
    catalog.put(ProductPermissionCatalog("tisseria", rule(ProductGrantService.GLOBAL_MANAGE)))
    catalog.put(ProductPermissionCatalog("escalia", emptyMap()))
    catalog.put(ProductPermissionCatalog("docflow", emptyMap()))

    roles.save(ProductRole("tisseria", "OWNER", "Administrateur", "", listOf(RolePermission(ProductGrantService.GLOBAL_MANAGE)), "1.0.0", principal = true))
    roles.save(ProductRole("tisseria", "GRANT", "Grant", "", listOf(RolePermission(ProductGrantService.TENANT_MANAGE)), "1.0.0"))
    roles.save(ProductRole("escalia", "MANAGER", "Gestionnaire", "", emptyList(), "1.0.0"))
    roles.save(ProductRole("escalia", "ACCOUNTANT", "Comptable", "", emptyList(), "1.0.0"))
    roles.save(ProductRole("escalia", "VIEWER", "Lecture seule", "", emptyList(), "1.0.0"))
    roles.save(ProductRole("docflow", "EDITOR", "Éditeur", "", emptyList(), "1.0.0"))

    // Platform admin
    saveMember("tisseria", "local", "platform-admin", setOf("OWNER"))
    saveMember("tisseria", "local", "grant-admin", setOf("GRANT"))
    // Collaborator Thomas Martin on Tisseria / local
    saveMember("tisseria", "local", "thomas-sub", setOf("OWNER"), firstName = "Thomas", lastName = "Martin")
    // Existing tenants on Escalia & Docflow
    saveMember("escalia", "gestion-horizon", "owner-h", setOf("MANAGER"))
    saveMember("escalia", "immobilier-boreal", "owner-b", setOf("MANAGER"))
    saveMember("escalia", "gestion-atlas", "owner-a", setOf("MANAGER"))
    saveMember("docflow", "local", "owner-d", setOf("EDITOR"))
  }

  @Test
  fun `assigns distinct contextual roles per product and tenant and computes summary counts`() {
    service.updateTenantAccess(admin, "local", "thomas-sub", "escalia", "gestion-horizon", true, setOf("MANAGER", "ACCOUNTANT"))
    val view = service.updateTenantAccess(admin, "local", "thomas-sub", "escalia", "immobilier-boreal", true, setOf("VIEWER"))

    assertThat(view.summary.accessibleProducts).isEqualTo(2)
    assertThat(view.summary.authorizedTenants).isEqualTo(3)
    assertThat(view.summary.assignedRoles).isEqualTo(4)

    val escalia = view.products.first { it.productId == "escalia" }
    assertThat(escalia.accessibleTenantCount).isEqualTo(2)
    assertThat(escalia.totalTenantCount).isEqualTo(3)
    assertThat(escalia.tenants.first { it.tenantId == "gestion-horizon" }.roles).containsExactlyInAnyOrder("MANAGER", "ACCOUNTANT")
    assertThat(escalia.tenants.first { it.tenantId == "immobilier-boreal" }.roles).containsExactly("VIEWER")
    assertThat(escalia.tenants.first { it.tenantId == "gestion-atlas" }.enabled).isFalse()
    assertThat(memberships.findByExternalId("escalia", "gestion-horizon", "thomas-sub")?.origin)
      .isEqualTo(MembershipOrigin.PLATFORM_GRANT)

    val docflow = view.products.first { it.productId == "docflow" }
    assertThat(docflow.accessibleTenantCount).isEqualTo(0)
    assertThat(docflow.tenants.first { it.tenantId == "local" }.enabled).isFalse()

    // Revoking access on immobilier-boreal removes grant & suspends membership
    val afterRevoke = service.updateTenantAccess(admin, "local", "thomas-sub", "escalia", "immobilier-boreal", false, emptySet())
    assertThat(afterRevoke.summary.authorizedTenants).isEqualTo(2)
    assertThat(afterRevoke.summary.assignedRoles).isEqualTo(3)
    assertThat(grantStore.find(ProductGrantKey("tisseria", "thomas-sub", "escalia"))?.grant?.tenantIds)
      .containsExactly("gestion-horizon")
    assertThat(invalidationEvents).isNotEmpty()
  }

  @Test
  fun `lists every known tenant and keeps the principal role opened without a grant`() {
    saveMember(
      "escalia",
      "compte-ouvert",
      "thomas-sub",
      setOf("OWNER"),
      origin = MembershipOrigin.ACCOUNT_OPENING,
    )

    val view = service.get(admin, "local", "thomas-sub")
    val escalia = view.products.first { it.productId == "escalia" }
    assertThat(escalia.tenants.map { it.tenantId }).contains(
      "compte-ouvert",
      "gestion-atlas",
      "gestion-horizon",
      "immobilier-boreal",
    )
    val opened = escalia.tenants.first { it.tenantId == "compte-ouvert" }
    assertThat(opened.enabled).isTrue()
    assertThat(opened.roles).containsExactly("OWNER")
    assertThat(escalia.tenants.first { it.tenantId == "gestion-atlas" }.enabled).isFalse()
    assertThat(grantStore.find(ProductGrantKey("tisseria", "thomas-sub", "escalia"))).isNull()

    val scoped = service.get(claims("grant-admin", "tisseria"), "local", "thomas-sub")
    assertThat(scoped.products.map { it.productId }).containsExactly("tisseria")
    assertThat(scoped.products.single().tenants.map { it.tenantId }).containsExactly("local")
  }

  @Test
  fun `a platform admin acting on another product still sees every tenant and the opened principal role`() {
    saveMember("escalia", "gestion-horizon", "platform-admin", setOf("MANAGER"))
    saveMember(
      "escalia",
      "compte-ouvert",
      "thomas-sub",
      setOf("OWNER"),
      origin = MembershipOrigin.ACCOUNT_OPENING,
    )
    requestedProduct = "escalia"

    val view = service.get(admin, "local", "thomas-sub")
    val escalia = view.products.first { it.productId == "escalia" }
    assertThat(escalia.tenants.map { it.tenantId }).contains("compte-ouvert", "gestion-atlas")
    val opened = escalia.tenants.first { it.tenantId == "compte-ouvert" }
    assertThat(opened.enabled).isTrue()
    assertThat(opened.roles).containsExactly("OWNER")
    assertThat(escalia.tenants.first { it.tenantId == "gestion-atlas" }.enabled).isFalse()
  }

  @Test
  fun `lists roles of the selected product rather than the working product`() {
    val grantAdmin = claims("grant-admin", "tisseria")
    val escaliaRoles = service.listTargetRoles(grantAdmin, "local", "escalia").map { it.code }
    assertThat(escaliaRoles).containsExactly("ACCOUNTANT", "MANAGER", "VIEWER")
    assertThat(escaliaRoles).doesNotContain("OWNER", "GRANT")
  }

  @Test
  fun `rejects unknown role code for target product`() {
    val ex = assertThrows<IamException> {
      service.updateTenantAccess(admin, "local", "thomas-sub", "escalia", "gestion-horizon", true, setOf("UNKNOWN_ROLE"))
    }
    assertThat(ex.code).isEqualTo(IamErrorCode.INVALID_REQUEST)
  }

  private fun saveMember(
    productId: String,
    tenantId: String,
    externalId: String,
    roleCodes: Set<String>,
    firstName: String? = null,
    lastName: String? = null,
    origin: MembershipOrigin = MembershipOrigin.GRANTED,
  ) {
    memberships.save(
      Membership(
        membershipId = "mem-${idSeq.incrementAndGet()}",
        productId = productId,
        tenantId = tenantId,
        externalId = externalId,
        roles = roleCodes,
        state = MembershipState.ACTIVE,
        origin = origin,
        securityIdentifiers = setOf(externalId),
        firstName = firstName,
        lastName = lastName,
        createdAt = clock.instant(),
      ),
    )
  }

  private fun rule(permission: String) = mapOf(permission to PermissionCommercialRule(permission, emptySet()))
  private fun claims(subject: String, clientId: String) =
    UserTokenClaims(
      subject = subject,
      preferredUsername = subject,
      email = "$subject@tisseria.example",
      username = subject,
      clientId = clientId,
      tokenUse = "access",
    )
}
