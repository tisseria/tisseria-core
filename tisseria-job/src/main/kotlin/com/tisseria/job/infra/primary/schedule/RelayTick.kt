package com.tisseria.job.infra.primary.schedule

import com.tisseria.job.domain.api.OutboxRelayApi
import java.util.concurrent.atomic.AtomicBoolean

class RelayTick(
  private val relay: OutboxRelayApi,
) {
  private val running = AtomicBoolean(false)

  fun run() {
    if (!running.compareAndSet(false, true)) {
      return
    }
    try {
      relay.publishPending()
    } finally {
      running.set(false)
    }
  }
}
