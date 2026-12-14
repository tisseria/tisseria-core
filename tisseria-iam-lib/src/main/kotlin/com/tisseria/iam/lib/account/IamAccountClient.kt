package com.tisseria.iam.lib.account

interface IamAccountClient {
  fun openAccount(account: OpenAccount): OpenedAccount

  fun createCollaborator(
    accessToken: String,
    tenantId: String,
    collaborator: NewCollaborator,
    productCode: String? = null,
  ): CreatedCollaborator

  fun listCollaborators(
    accessToken: String,
    tenantId: String,
    productCode: String? = null,
  ): List<CollaboratorSeat>
}

data class CollaboratorSeat(
  val membershipId: String,
  val externalId: String,
  val roles: Set<String>,
  val state: String,
  val origin: String,
  val username: String? = null,
  val firstName: String? = null,
  val lastName: String? = null,
  val email: String? = null,
)

class OpenAccount @JvmOverloads constructor(
  val username: String,
  val email: String,
  val password: String,
  val consumerReference: String,
  val membershipUsername: String? = null,
  val firstName: String? = null,
  val lastName: String? = null,
  val phoneNumber: String? = null,
) {
  override fun toString(): String =
    "OpenAccount(username=$username, email=$email, consumerReference=$consumerReference)"
}

data class OpenedAccount(
  val tenantId: String,
  val membershipId: String,
  val role: String,
  val origin: String,
)

class NewCollaborator @JvmOverloads constructor(
  val username: String,
  val firstName: String,
  val lastName: String,
  val email: String,
  val roles: Set<String>,
  val phoneNumber: String? = null,
) {
  override fun toString(): String = "NewCollaborator(username=$username, email=$email)"
}

class CreatedCollaborator(
  val membershipId: String,
  val username: String,
  val firstName: String,
  val lastName: String,
  val loginUsername: String,
  val identityCreated: Boolean,
  val invitationSent: Boolean,
  val temporaryPassword: String? = null,
) {
  override fun toString(): String =
    "CreatedCollaborator(membershipId=$membershipId, username=$username, identityCreated=$identityCreated)"
}

class IamAccountException(
  val status: Int,
  message: String,
) : RuntimeException(message)