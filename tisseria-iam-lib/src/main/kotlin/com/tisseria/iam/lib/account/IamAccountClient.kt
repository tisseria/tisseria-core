package com.tisseria.iam.lib.account

interface IamAccountClient {
  fun openAccount(account: OpenAccount): OpenedAccount
}

class OpenAccount(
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

class IamAccountException(
  val status: Int,
  message: String,
) : RuntimeException(message)