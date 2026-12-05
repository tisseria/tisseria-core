package com.tisseria.iam.lib.account

interface IamAccountClient {
  fun openAccount(account: OpenAccount): OpenedAccount
}

class OpenAccount(
  val username: String,
  val email: String,
  val password: String,
  val consumerReference: String,
) {
  override fun toString(): String =
    "OpenAccount(username=$username, email=$email, consumerReference=$consumerReference)"
}

data class OpenedAccount(
  val userId: String,
  val tenantId: String,
  val membershipId: String,
  val role: String,
  val origin: String,
)

class IamAccountException(
  val status: Int,
  message: String,
) : RuntimeException(message)
