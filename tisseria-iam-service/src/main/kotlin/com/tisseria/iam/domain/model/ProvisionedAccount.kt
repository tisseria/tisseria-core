package com.tisseria.iam.domain.model

data class ProvisionedAccount(
  val productId: String,
  val userId: String,
  val tenantId: String,
  val membershipId: String,
  val subject: String,
  val consumerReference: String,
  val role: String,
  val origin: MembershipOrigin,
)
