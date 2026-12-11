package com.tisseria.iam.infra.converter

import com.tisseria.iam.domain.api.CollaboratorProductAccess
import com.tisseria.iam.domain.api.CreateCollaboratorCommand
import com.tisseria.iam.domain.api.CreatedCollaborator
import com.tisseria.iam.generated.model.CreateCollaboratorRequest
import com.tisseria.iam.generated.model.CreateCollaboratorResponse
import org.springframework.stereotype.Component

@Component
class CollaboratorOpenApiConverter(
  private val membershipConverter: MembershipOpenApiConverter,
) {
  fun toCommand(request: CreateCollaboratorRequest): CreateCollaboratorCommand =
    CreateCollaboratorCommand(
      username = request.username,
      firstName = request.firstName,
      lastName = request.lastName,
      email = request.email,
      phoneNumber = request.phoneNumber,
      roles = request.roles.toSet(),
      sendInvitation = request.sendInvitation ?: false,
      productAccess =
        (request.productAccess ?: emptyList()).map { row ->
          CollaboratorProductAccess(
            targetProductId = row.targetProductId,
            productGlobal = row.productGlobal ?: false,
            tenantIds = row.tenantIds?.toSet() ?: emptySet(),
          )
        },
    )

  fun toResponse(created: CreatedCollaborator): CreateCollaboratorResponse =
    CreateCollaboratorResponse(
      membership = membershipConverter.convert(created.membership),
      loginUsername = created.loginUsername,
      identityCreated = created.identityCreated,
      invitationSent = created.invitationSent,
      temporaryPassword = created.temporaryPassword,
    )
}