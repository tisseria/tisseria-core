package com.tisseria.iam.testutil.fluent

import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.domain.model.MembershipOrigin
import com.tisseria.iam.domain.model.MembershipState
import org.assertj.core.api.Assertions.assertThat

class MembershipTesterResult(
  private val membership: Membership,
) {
  fun assertLocated(productId: String, tenantId: String, userId: String): MembershipTesterResult {
    assertThat(membership.productId).isEqualTo(productId)
    assertThat(membership.tenantId).isEqualTo(tenantId)
    assertThat(membership.userId).isEqualTo(userId)
    assertThat(membership.membershipId).isNotBlank()
    return this
  }

  fun assertState(state: MembershipState): MembershipTesterResult {
    assertThat(membership.state).isEqualTo(state)
    return this
  }

  fun assertRoles(vararg roles: String): MembershipTesterResult {
    assertThat(membership.roles).containsExactlyInAnyOrder(*roles)
    return this
  }

  fun assertOrigin(origin: MembershipOrigin): MembershipTesterResult {
    assertThat(membership.origin).isEqualTo(origin)
    return this
  }

  fun assertSameMembership(other: MembershipTesterResult): MembershipTesterResult {
    assertThat(membership.membershipId).isEqualTo(other.membership.membershipId)
    assertThat(membership.productId).isEqualTo(other.membership.productId)
    assertThat(membership.tenantId).isEqualTo(other.membership.tenantId)
    assertThat(membership.userId).isEqualTo(other.membership.userId)
    assertThat(membership.roles).isEqualTo(other.membership.roles)
    assertThat(membership.state).isEqualTo(other.membership.state)
    assertThat(membership.origin).isEqualTo(other.membership.origin)
    return this
  }
}

class MembershipListTesterResult(
  private val memberships: List<Membership>,
) {
  fun hasUsers(vararg userIds: String): MembershipListTesterResult {
    assertThat(memberships.map { it.userId }).containsExactlyInAnyOrder(*userIds)
    return this
  }
}
