package com.tisseria.iam.infra.converter

import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.domain.model.MembershipOrigin as DomainMembershipOrigin
import com.tisseria.iam.domain.model.MembershipState as DomainMembershipState
import com.tisseria.iam.generated.model.MembershipListResponse
import com.tisseria.iam.generated.model.MembershipOrigin
import com.tisseria.iam.generated.model.MembershipResponse
import com.tisseria.iam.generated.model.MembershipState
import java.time.OffsetDateTime
import java.time.ZoneOffset
import org.springframework.stereotype.Component

@Component
class MembershipOpenApiConverter(
  private val identityEnricher: MembershipIdentityEnricher,
) {

  fun convert(membership: Membership): MembershipResponse =
    MembershipResponse(
      membershipId = membership.membershipId,
      productId = membership.productId,
      tenantId = membership.tenantId,
      externalId = membership.externalId,
      roles = membership.roles.toList(),
      state = toApi(membership.state),
      origin = toApi(membership.origin),
      username = membership.username,
      firstName = membership.firstName,
      lastName = membership.lastName,
      phoneNumber = membership.phoneNumber,
      email = membership.email,
      createdAt = membership.createdAt?.toOffset(),
      lastLoginAt = membership.lastLoginAt?.toOffset(),
      emailVerified = identityEnricher.emailVerified(membership),
    )

  fun convertList(memberships: List<Membership>): MembershipListResponse =
    MembershipListResponse(memberships = memberships.map(::convert))

  private fun toApi(state: DomainMembershipState): MembershipState =
    when (state) {
      DomainMembershipState.ACTIVE -> MembershipState.ACTIVE
      DomainMembershipState.SUSPENDED -> MembershipState.SUSPENDED
      DomainMembershipState.REMOVED -> MembershipState.REMOVED
      DomainMembershipState.PENDING -> MembershipState.INVITED
      DomainMembershipState.INVITED -> MembershipState.INVITED
      DomainMembershipState.ACTIVATION_PENDING -> MembershipState.ACTIVATION_PENDING
    }

  private fun toApi(origin: DomainMembershipOrigin): MembershipOrigin =
    when (origin) {
      DomainMembershipOrigin.ACCOUNT_OPENING -> MembershipOrigin.ACCOUNT_OPENING
      DomainMembershipOrigin.GRANTED -> MembershipOrigin.GRANTED
    }

  private fun java.time.Instant.toOffset(): OffsetDateTime = atOffset(ZoneOffset.UTC)
}
