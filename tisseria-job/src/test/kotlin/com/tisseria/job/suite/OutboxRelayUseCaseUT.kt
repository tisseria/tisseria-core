package com.tisseria.job.suite

import com.tisseria.job.tester.unit.OutboxRelayUnitTester
import com.tisseria.job.usecase.OutboxRelayUseCase

class OutboxRelayUseCaseUT : OutboxRelayUseCase() {
  override val tester = OutboxRelayUnitTester()
}
