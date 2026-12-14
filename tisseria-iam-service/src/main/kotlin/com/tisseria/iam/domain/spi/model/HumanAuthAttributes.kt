package com.tisseria.iam.domain.spi.model

data class HumanAuthAttributes(
  val emailVerified: Boolean?,
  val email: String? = null,
  val phoneNumber: String? = null,
  val phoneVerified: Boolean? = null,
)