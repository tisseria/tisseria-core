package com.tisseria.iam.domain.spi

data class CollaboratorInvitation(
  val productId: String,
  val tenantId: String,
  val email: String,
  val displayName: String,
  val loginUsername: String,
  val productDisplayName: String,
)

interface CollaboratorInvitationPort {
  fun available(): Boolean
  fun send(invitation: CollaboratorInvitation): Boolean
}