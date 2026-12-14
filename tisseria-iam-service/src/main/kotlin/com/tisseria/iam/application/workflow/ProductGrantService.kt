package com.tisseria.iam.application.workflow

import com.tisseria.iam.domain.api.ProductGrant
import com.tisseria.iam.domain.api.ProductGrantApi
import com.tisseria.iam.domain.api.ProductGrantKey
import com.tisseria.iam.domain.api.ResolveEffectiveAccessApi
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.MembershipState
import com.tisseria.iam.domain.model.UserTokenClaims
import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MachineClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MembershipRepositorySpi
import com.tisseria.iam.domain.spi.PermissionCatalogSpi
import com.tisseria.iam.domain.spi.ProductGrantStore
import java.time.Clock

class ProductGrantService(
  private val store: ProductGrantStore,
  private val memberships: MembershipRepositorySpi,
  private val humans: HumanClientProductRegistrySpi,
  private val machines: MachineClientProductRegistrySpi,
  private val catalog: PermissionCatalogSpi,
  private val effectiveAccess: ResolveEffectiveAccessApi,
  private val accessGuard: AccountAccessGuard,
  private val clock: Clock,
  private val platformAuthorityTenant: String?,
  private val actingProduct: HumanActingProduct? = null,
) : ProductGrantApi {
  override fun assertAdministrationScope(caller: UserTokenClaims, key: ProductGrantKey) {
    val identity = callerIdentity(caller)
    val normalized = validateKey(key)
    val grant = store.find(normalized)?.grant ?: ProductGrant()
    authorize(caller, identity, normalized.targetProductId, grant.productGlobal, grant.tenantIds)
  }

  override fun get(caller: UserTokenClaims, key: ProductGrantKey): ProductGrant {
    assertAdministrationScope(caller, key)
    val normalized = validateKey(key)
    return store.find(normalized)?.grant ?: ProductGrant()
  }

  override fun replace(caller: UserTokenClaims, key: ProductGrantKey, grant: ProductGrant): ProductGrant {
    val identity = callerIdentity(caller)
    val normalized = validateKey(key)
    if ((grant.productGlobal && grant.tenantIds.isNotEmpty()) || grant.tenantIds.size > 1000 ||
      grant.tenantIds.any { it.isBlank() || it != it.trim() || it.length > 256 }
    ) invalid("Invalid tenant selection")
    val current = store.find(normalized)
    val before = current?.grant ?: ProductGrant()
    authorize(caller, identity, normalized.targetProductId,
      before.productGlobal || grant.productGlobal, before.tenantIds + grant.tenantIds)
    if ((grant.productGlobal || grant.tenantIds.isNotEmpty()) && !hasSourceMembershipForGrant(normalized.sourceProductId, normalized.subject)) {
      invalid("Subject must have an active source membership")
    }
    if ((grant.tenantIds - before.tenantIds).any { memberships.listByTenant(normalized.targetProductId, it).isEmpty() }) {
      invalid("Unknown target tenant")
    }
    if (before == grant) return before
    if (!store.replace(normalized, current?.revision, grant)) {
      throw IamException(IamErrorCode.GRANT_CONFLICT, "Grant changed concurrently")
    }
    return grant
  }

  override fun allows(caller: UserTokenClaims, targetProductId: String, tenantId: String?): Boolean {
    val (source, subject) = callerIdentity(caller)
    val target = product(targetProductId)
    if (tenantId != null && (tenantId.isBlank() || tenantId != tenantId.trim() || tenantId.length > 256)) {
      invalid("Invalid tenant")
    }
    if (source == target || memberships.listActiveByProductAndExternalId(source, subject).isEmpty()) return false
    if (store.find(ProductGrantKey(source, subject, target))?.grant?.allows(tenantId) != true) return false
    return catalog.findCatalog(target) != null &&
      (tenantId == null || memberships.listByTenant(target, tenantId).isNotEmpty())
  }

  private fun callerIdentity(caller: UserTokenClaims): Pair<String, String> {
    val client = caller.clientId?.trim()?.takeIf { it.isNotEmpty() } ?: denied()
    if (caller.tokenUse != "access" || machines.productCodeForMachineClient(client) != null ||
      caller.expiresAt?.let { !clock.instant().isBefore(it) } == true
    ) denied()
    val source =
      actingProduct?.resolve(caller)
        ?: humans.productCodeForHumanClient(client)?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        ?: denied()
    val subject = caller.subject.trim().takeIf { it.isNotEmpty() } ?: denied()
    accessGuard.assertTokenAllowed(caller.username, subject, caller.issuedAt)
    return source to subject
  }

  private fun authorize(
    caller: UserTokenClaims,
    identity: Pair<String, String>,
    target: String,
    requiresGlobal: Boolean,
    tenants: Set<String>,
  ) {
    val (source, subject) = identity
    if (source == PLATFORM_PRODUCT && platformAuthorityTenant?.takeIf { it.isNotBlank() }?.let {
        hasPermission(caller, PLATFORM_PRODUCT, it, GLOBAL_MANAGE)
      } == true
    ) return
    if (requiresGlobal || source != target) denied()
    val authorized = if (tenants.isEmpty()) {
      memberships.listActiveByProductAndExternalId(target, subject)
        .any { hasPermission(caller, target, it.tenantId, TENANT_MANAGE) }
    } else {
      tenants.all { hasPermission(caller, target, it, TENANT_MANAGE) }
    }
    if (!authorized) denied()
  }

  private fun hasPermission(caller: UserTokenClaims, product: String, tenant: String, permission: String): Boolean =
    try {
      // Grant administration binds to the immutable subject, never a username/email alias.
      val context = effectiveAccess.resolveForHuman(
        caller.copy(membershipId = null, preferredUsername = null, email = null, username = null),
        tenant,
      )
      context.productId == product && permission in context.effectivePermissions
    } catch (e: IamException) {
      if (e.code != IamErrorCode.ACCESS_DENIED) throw e
      false
    }

  private fun validateKey(key: ProductGrantKey): ProductGrantKey {
    val source = product(key.sourceProductId)
    val target = product(key.targetProductId)
    if (source == target || key.subject.isBlank() || key.subject != key.subject.trim() || key.subject.length > 256) {
      invalid("A subject and distinct source and target products are required")
    }
    if (catalog.findCatalog(source) == null || catalog.findCatalog(target) == null) invalid("Unknown product")
    return ProductGrantKey(source, key.subject, target)
  }

  private fun product(value: String): String =
    value.trim().lowercase().takeIf { it.matches(Regex("[a-z0-9][a-z0-9-]{0,62}")) } ?: invalid("Invalid product")

  private fun hasSourceMembershipForGrant(productId: String, subject: String): Boolean {
    val product = productId.trim().lowercase()
    val normalizedSubject = subject.trim()
    if (normalizedSubject.isEmpty()) return false
    return memberships.listByProduct(product).any { membership ->
      membership.externalId == normalizedSubject &&
        membership.state in SOURCE_MEMBERSHIP_STATES_FOR_GRANT
    }
  }

  private fun denied(): Nothing = throw IamException(IamErrorCode.ACCESS_DENIED, "Outside grant administration scope")
  private fun invalid(message: String): Nothing = throw IamException(IamErrorCode.INVALID_REQUEST, message)

  companion object {
    private val SOURCE_MEMBERSHIP_STATES_FOR_GRANT =
      setOf(MembershipState.ACTIVE, MembershipState.INVITED, MembershipState.ACTIVATION_PENDING, MembershipState.PENDING)
    const val GLOBAL_MANAGE = "cross-product-global-grants-manage"
    const val TENANT_MANAGE = "cross-product-tenant-grants-manage"
    private const val PLATFORM_PRODUCT = "tisseria"
  }
}
