package com.tisseria.iam.lib.jwt

import java.time.Instant

data class InternalAccessTokenMintRequest(
  val subject: String,
  val productId: String,
  val clientId: String,
  val callerType: String,
  val userId: String? = null,
  val scopes: List<String> = emptyList(),
  val tenantId: String? = null,
  val issuedAt: Instant = Instant.now(),
)