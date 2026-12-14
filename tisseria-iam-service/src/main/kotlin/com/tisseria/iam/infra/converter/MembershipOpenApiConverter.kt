package com.tisseria.iam.infra.converter

import com.tisseria.iam.domain.api.PersonSeats
import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.domain.model.MembershipOrigin as DomainMembershipOrigin
import com.tisseria.iam.domain.model.MembershipState as DomainMembershipState
import com.tisseria.iam.generated.model.MembershipListResponse
import com.tisseria.iam.generated.model.MembershipOrigin
import com.tisseria.iam.generated.model.MembershipResponse
import com.tisseria.iam.generated.model.MembershipState
import com.tisseria.iam.generated.model.PersonSeatResponse
import com.tisseria.iam.generated.model.PersonSeatsResponse
import java.time.OffsetDateTime
import java.time.ZoneOffset
import org.springframework.stereotype.Component

@Component
class MembershipOpenApiConverter(
  private val identityEnricher: MembershipIdentityEnricher,
) {

  fun convert(membership: Membership, readSignInContact: Boolean = false): MembershipResponse {
    val contact = if (readSignInContact) identityEnricher.contact(membership) else null
    return MembershipResponse(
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
      phoneNumber = membership.phoneNumber ?: contact?.phoneNumber,
      email = membership.email ?: contact?.email,
      createdAt = membership.createdAt?.toOffset(),
      lastLoginAt = membership.lastLoginAt?.toOffset(),
      emailVerified = if (readSignInContact) contact?.emailVerified else identityEnricher.emailVerified(membership),
      phoneVerified = membership.phoneVerified ?: contact?.phoneVerified,
    )
  }

  fun convertSeats(view: PersonSeats): PersonSeatsResponse =
    PersonSeatsResponse(
      externalId = view.person.externalId,
      seats = view.seats.map { seat ->
        PersonSeatResponse(
          membershipId = seat.membershipId,
          productId = seat.productId,
          tenantId = seat.tenantId,
          roles = seat.roles.toList(),
          state = toApi(seat.state),
          origin = toApi(seat.origin),
        )
      },
      username = view.person.username,
      firstName = view.person.firstName,
      lastName = view.person.lastName,
      email = view.person.email,
      phoneNumber = view.person.phoneNumber,
      phoneVerified = view.person.phoneVerified,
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
      DomainMembershipOrigin.PLATFORM_GRANT -> MembershipOrigin.PLATFORM_GRANT
    }

  private fun java.time.Instant.toOffset(): OffsetDateTime = atOffset(ZoneOffset.UTC)
}
