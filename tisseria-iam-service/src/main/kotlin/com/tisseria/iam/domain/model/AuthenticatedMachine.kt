package com.tisseria.iam.domain.model

data class AuthenticatedMachine(
  val authenticated: Boolean,
  val clientId: String,
  val productCode: String,
  val scopes: List<String>,
)