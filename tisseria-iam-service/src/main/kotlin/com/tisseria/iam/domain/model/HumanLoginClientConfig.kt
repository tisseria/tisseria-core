package com.tisseria.iam.domain.model

data class HumanLoginClientConfig(
  val userPoolId: String,
  val clientId: String,
  val clientSecret: String,
)