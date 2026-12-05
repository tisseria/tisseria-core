package com.tisseria.job.domain.model

data class OutboxMessage(
  val id: String,
  val payload: String,
)
