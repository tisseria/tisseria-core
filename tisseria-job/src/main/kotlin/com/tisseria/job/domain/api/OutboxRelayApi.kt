package com.tisseria.job.domain.api

interface OutboxRelayApi {
  fun publishPending()
}
