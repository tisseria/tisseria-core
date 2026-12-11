package com.tisseria.iam.domain.spi

import com.tisseria.iam.domain.model.ActiveMembership
import com.tisseria.iam.domain.model.ProductPermissionCatalog
import com.tisseria.iam.domain.model.RolePermission
import com.tisseria.iam.domain.model.TenantEntitlement
import java.time.Instant

interface MembershipResolverSpi {
  fun findMembershipByMembershipId(productId: String, tenantId: String, membershipId: String): ActiveMembership?

  fun findMembershipByExternalId(productId: String, tenantId: String, externalId: String): ActiveMembership?
}

interface RolePermissionResolverSpi {
  fun resolvePermissions(productId: String, roles: Set<String>): Set<String>

  fun resolveGrants(productId: String, roles: Set<String>): List<RolePermission>
}

interface PermissionCatalogSpi {
  fun findCatalog(productId: String): ProductPermissionCatalog?

  fun listProductCodes(): List<String> = emptyList()
}

interface EntitlementResolverSpi {
  fun findEntitlements(productId: String, tenantId: String, now: Instant): List<TenantEntitlement>
}