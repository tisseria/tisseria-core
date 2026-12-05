package com.tisseria.job.usecase

import com.tisseria.job.tester.OutboxRelayTester
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

abstract class OutboxRelayUseCase {
  protected abstract val tester: OutboxRelayTester

  @BeforeEach
  fun reset() {
    tester.clear()
  }

  @Test
  fun `a pending row is sent and then left behind`() {
    tester.givenPending("inv-1", "escalia", PAYLOAD)

    tester.publish()

    tester.assertSent("inv-1", PAYLOAD)
  }

  @Test
  fun `a row for another product stays pending`() {
    tester.givenPending("inv-escalia", "escalia", PAYLOAD)
    tester.givenPending("inv-tisseria", "tisseria", OTHER)

    tester.publish()

    tester.assertSent("inv-escalia", PAYLOAD)
    tester.assertStillPending("inv-tisseria")
  }

  @Test
  fun `a broker failure leaves the row unpublished`() {
    tester.givenPending("inv-1", "escalia", PAYLOAD)
    tester.failBroker()

    tester.publishExpectingFailure()

    tester.assertStillPending("inv-1")
  }

  companion object {
    private const val PAYLOAD =
      """{"eventType":"AccessContextInvalidated","invalidationId":"inv-1","reason":"MEMBERSHIP_SUSPENDED"}"""
    private const val OTHER =
      """{"eventType":"AccessContextInvalidated","invalidationId":"inv-tisseria","reason":"MEMBERSHIP_SUSPENDED"}"""
  }
}
