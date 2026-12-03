package com.tisseria.iam.suite

import com.tisseria.iam.tester.GatewayInternalTester
import com.tisseria.iam.tester.integration.GatewayInternalIntegrationTester
import com.tisseria.iam.testutil.annotation.IntegrationTest
import com.tisseria.iam.usecase.GatewayInternalUseCase
import org.springframework.beans.factory.annotation.Autowired

@IntegrationTest
class GatewayInternalUseCaseIT : GatewayInternalUseCase() {

  @Autowired
  private lateinit var integrationTester: GatewayInternalIntegrationTester

  override val tester: GatewayInternalTester
    get() = integrationTester
}
