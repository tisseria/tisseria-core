package com.tisseria.iam.suite

import com.tisseria.iam.tester.GatewayInternalTester
import com.tisseria.iam.tester.unit.GatewayInternalUnitTester
import com.tisseria.iam.usecase.GatewayInternalUseCase

class GatewayInternalUseCaseUT : GatewayInternalUseCase() {
  override val tester: GatewayInternalTester = GatewayInternalUnitTester()
}
