package com.tisseria.iam.infra.converter

import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.domain.model.MembershipOrigin as DomainMembershipOrigin
import com.tisseria.iam.domain.model.MembershipState as DomainMembershipState
import com.tisseria.iam.generated.model.MembershipListResponse
import com.tisseria.iam.generated.model.MembershipOrigin
import com.tisseria.iam.generated.model.MembershipResponse
import com.tisseria.iam.generated.model.MembershipState
import org.springframework.stereotype.Component

@Component
class MembershipOpenApiConverter {

  fun convert(membership: Membership): MembershipResponse =
    MembershipResponse(
      membershipId = membership.membershipId,
      productId = membership.productId,
      tenantId = membership.tenantId,
      userId = membership.userId,
      roles = membership.roles.toList(),
      state = toApi(membership.state),
      origin = toApi(membership.origin),
    )

  fun convertList(memberships: List<Membership>): MembershipListResponse =
    MembershipListResponse(memberships = memberships.map(::convert))

  private fun toApi(state: DomainMembershipState): MembershipState =
    when (state) {
      DomainMembershipState.ACTIVE -> MembershipState.ACTIVE
      DomainMembershipState.SUSPENDED -> MembershipState.SUSPENDED
      DomainMembershipState.REMOVED -> MembershipState.REMOVED
      DomainMembershipState.PENDING -> error("Pending membership is not part of this API")
    }

  private fun toApi(origin: DomainMembershipOrigin): MembershipOrigin =
    when (origin) {
      DomainMembershipOrigin.ACCOUNT_OPENING -> MembershipOrigin.ACCOUNT_OPENING
      DomainMembershipOrigin.GRANTED -> MembershipOrigin.GRANTED
    }
}
