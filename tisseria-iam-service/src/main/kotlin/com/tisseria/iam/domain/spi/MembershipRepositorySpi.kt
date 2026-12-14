package com.tisseria.iam.domain.spi

import com.tisseria.iam.domain.model.Membership

interface MembershipRepositorySpi : MembershipResolverSpi {
  fun findByMembershipId(productId: String, tenantId: String, membershipId: String): Membership?

  fun findByExternalId(productId: String, tenantId: String, externalId: String): Membership?

  fun listByTenant(productId: String, tenantId: String): List<Membership>

  fun listByProduct(productId: String): List<Membership>

  fun listActiveByProductAndExternalId(productId: String, externalId: String): List<Membership>

  /** Every seat of one person, across products and tenants. */
  fun listByExternalId(externalId: String): List<Membership>

  fun save(membership: Membership)
}