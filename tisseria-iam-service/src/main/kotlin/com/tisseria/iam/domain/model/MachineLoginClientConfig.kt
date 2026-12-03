package com.tisseria.iam.domain.model

data class MachineLoginClientConfig(
  val clientId: String,
  val clientSecret: String,
  val scope: String,
)