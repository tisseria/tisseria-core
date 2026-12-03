package com.tisseria.iam.testutil

import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

class MutableClock(
  start: Instant,
) : Clock() {
  private val start = start
  private var current = start

  fun reset() {
    current = start
  }

  fun advance(duration: Duration) {
    current = current.plus(duration)
  }

  override fun getZone(): ZoneId = ZoneOffset.UTC

  override fun instant(): Instant = current

  override fun withZone(zone: ZoneId): Clock = this

  companion object {
    val START: Instant = Instant.parse("2026-06-01T12:00:00Z")
  }
}
