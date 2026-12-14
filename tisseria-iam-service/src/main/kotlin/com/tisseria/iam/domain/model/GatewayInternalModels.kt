package com.tisseria.iam.domain.model

enum class CallerType {
  H2M,
  M2M,
}

data class RegisteredClient(
  val clientId: String,
  val productId: String,
  val callerType: CallerType,
)

data class ProductIdentityMapping(
  val productId: String,
  val subject: String,
  val membershipId: String,
  val active: Boolean = true,
  val tenantId: String? = null,
)
