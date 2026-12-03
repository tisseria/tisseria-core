package com.tisseria.iam.domain.model

data class HumanLoginTokens(
  val accessToken: String,
  val tokenType: String,
  val expiresInSeconds: Int,
  val refreshToken: String? = null,
)