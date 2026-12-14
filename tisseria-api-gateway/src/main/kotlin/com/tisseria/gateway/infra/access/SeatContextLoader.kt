package com.tisseria.gateway.infra.access

data class SeatContext(
  val tenantId: String,
  val membershipId: String,
  val json: String,
)

fun interface SeatContextLoader {
  fun seat(humanBearer: String, productId: String, subject: String, tenantId: String): SeatContext?
}
