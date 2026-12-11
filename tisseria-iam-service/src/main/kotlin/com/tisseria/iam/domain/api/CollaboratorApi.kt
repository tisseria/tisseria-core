package com.tisseria.iam.domain.api

import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.domain.model.UserTokenClaims

data class CollaboratorProductAccess(
  val targetProductId: String,
  val productGlobal: Boolean = false,
  val tenantIds: Set<String> = emptySet(),
)

data class CreateCollaboratorCommand(
  val username: String,
  val firstName: String,
  val lastName: String,
  val email: String,
  val phoneNumber: String?,
  val roles: Set<String>,
  val sendInvitation: Boolean,
  val productAccess: List<CollaboratorProductAccess> = emptyList(),
)

data class CreatedCollaborator(
  val membership: Membership,
  val loginUsername: String,
  val identityCreated: Boolean,
  val invitationSent: Boolean,
  val temporaryPassword: String?,
)

interface CollaboratorApi {
  fun create(caller: UserTokenClaims, tenantId: String, command: CreateCollaboratorCommand): CreatedCollaborator
}