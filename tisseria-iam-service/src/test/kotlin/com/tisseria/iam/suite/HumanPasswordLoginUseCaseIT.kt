package com.tisseria.iam.suite

import com.tisseria.iam.tester.HumanPasswordLoginTester
import com.tisseria.iam.tester.integration.HumanPasswordLoginIntegrationTester
import com.tisseria.iam.testutil.annotation.IntegrationTest
import com.tisseria.iam.usecase.HumanPasswordLoginUseCase
import org.springframework.beans.factory.annotation.Autowired

@IntegrationTest
class HumanPasswordLoginUseCaseIT : HumanPasswordLoginUseCase() {
  @Autowired
  private lateinit var integrationTester: HumanPasswordLoginIntegrationTester

  override val tester: HumanPasswordLoginTester
    get() = integrationTester
}
