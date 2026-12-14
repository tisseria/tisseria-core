package com.tisseria.iam.domain.api

import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.domain.model.Person
import com.tisseria.iam.domain.model.UserTokenClaims

interface MembershipApi {
  fun list(caller: UserTokenClaims, tenantId: String): List<Membership>

  fun get(caller: UserTokenClaims, tenantId: String, membershipId: String): Membership

  fun create(caller: UserTokenClaims, tenantId: String, externalId: String, roles: Set<String>): Membership

  fun suspend(caller: UserTokenClaims, tenantId: String, membershipId: String): Membership

  fun activate(caller: UserTokenClaims, tenantId: String, membershipId: String): Membership

  fun remove(caller: UserTokenClaims, tenantId: String, membershipId: String): Membership

  fun replaceRoles(caller: UserTokenClaims, tenantId: String, membershipId: String, roles: Set<String>): Membership

  fun updateProfile(
    caller: UserTokenClaims,
    tenantId: String,
    membershipId: String,
    firstName: String,
    lastName: String,
    phoneNumber: String?,
  ): Membership

  fun listSeats(caller: UserTokenClaims, tenantId: String, membershipId: String): PersonSeats
}

data class PersonSeats(
  val person: Person,
  val seats: List<Membership>,
)