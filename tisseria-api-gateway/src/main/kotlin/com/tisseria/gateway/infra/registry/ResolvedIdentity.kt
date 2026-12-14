package com.tisseria.gateway.infra.registry

data class ResolvedIdentity(
  val productId: String,
  val subject: String,
  val userId: String,
  val tenantId: String? = null,
)