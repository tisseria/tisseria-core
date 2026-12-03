package com.tisseria.gateway.infra.registry

data class RegisteredClient(
  val clientId: String,
  val productId: String,
  val callerType: CallerType,
)

enum class CallerType {
  H2M,
  M2M,
}