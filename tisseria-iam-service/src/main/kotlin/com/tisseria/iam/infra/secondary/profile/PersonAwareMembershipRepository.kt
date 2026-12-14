package com.tisseria.iam.infra.secondary.profile

import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.domain.model.Person
import com.tisseria.iam.domain.spi.MembershipRepositorySpi
import com.tisseria.iam.domain.spi.PersonRepositorySpi

/**
 * The person is the profile. Each seat keeps a copy so existing membership reads stay valid.
 * A save creates the person from the seat when none exists, then copies the person onto the seat.
 */
class PersonAwareMembershipRepository(
  private val memberships: MembershipRepositorySpi,
  private val persons: PersonRepositorySpi,
) : MembershipRepositorySpi by memberships {

  override fun save(membership: Membership) {
    val normalized = membership.normalized()
    if (normalized.externalId.isEmpty()) {
      memberships.save(normalized)
      return
    }
    val person =
      persons.findByExternalId(normalized.externalId)
        ?: Person.fromNewSeat(normalized).also(persons::save)
    memberships.save(person.applyTo(normalized))
  }

  override fun findByMembershipId(productId: String, tenantId: String, membershipId: String): Membership? =
    memberships.findByMembershipId(productId, tenantId, membershipId)?.let(::overlay)

  override fun findByExternalId(productId: String, tenantId: String, externalId: String): Membership? =
    memberships.findByExternalId(productId, tenantId, externalId)?.let(::overlay)

  override fun listByTenant(productId: String, tenantId: String): List<Membership> =
    memberships.listByTenant(productId, tenantId).map(::overlay)

  override fun listByProduct(productId: String): List<Membership> =
    memberships.listByProduct(productId).map(::overlay)

  override fun listActiveByProductAndExternalId(productId: String, externalId: String): List<Membership> =
    memberships.listActiveByProductAndExternalId(productId, externalId).map(::overlay)

  override fun listByExternalId(externalId: String): List<Membership> =
    memberships.listByExternalId(externalId).map(::overlay)

  private fun overlay(membership: Membership): Membership {
    val person = persons.findByExternalId(membership.externalId) ?: return membership
    return person.applyTo(membership)
  }
}
