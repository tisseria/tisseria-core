package com.tisseria.iam.domain.spi

import com.tisseria.iam.domain.model.Membership

interface MembershipRepositorySpi : MembershipResolverSpi {
  fun find(productId: String, tenantId: String, userId: String): Membership?

  fun listByTenant(productId: String, tenantId: String): List<Membership>

  fun listByProduct(productId: String): List<Membership>

  fun save(membership: Membership)
}
