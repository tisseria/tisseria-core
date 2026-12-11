package com.tisseria.iam.domain.validator

import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.domain.model.MembershipState

object MembershipRules {
  const val PRINCIPAL = "OWNER"

  fun normalizeRoles(roles: Set<String>): Set<String> =
    roles.map { it.trim() }.filter { it.isNotEmpty() }.toSet()

  fun wouldRemoveLastActivePrincipal(
    memberships: List<Membership>,
    targetMembershipId: String,
    nextState: MembershipState,
    nextRoles: Set<String>,
    principalRole: String,
  ): Boolean {
    val targetIsActivePrincipal =
      memberships.any { membership ->
        membership.membershipId == targetMembershipId && holdsPrincipal(membership, principalRole)
      }
    if (!targetIsActivePrincipal) {
      return false
    }
    val anotherActivePrincipal =
      memberships.any { membership ->
        membership.membershipId != targetMembershipId && holdsPrincipal(membership, principalRole)
      }
    val targetRemainsPrincipal = nextState == MembershipState.ACTIVE && principalRole in nextRoles
    return !anotherActivePrincipal && !targetRemainsPrincipal
  }

  private fun holdsPrincipal(membership: Membership, principalRole: String): Boolean =
    membership.state == MembershipState.ACTIVE && principalRole in membership.roles
}