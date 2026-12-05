package com.tisseria.job.tester

interface OutboxRelayTester {
  fun clear()

  fun givenPending(id: String, productId: String, payload: String)

  fun publish()

  fun failBroker()

  fun publishExpectingFailure()

  fun assertSent(id: String, payload: String)

  fun assertStillPending(id: String)
}
