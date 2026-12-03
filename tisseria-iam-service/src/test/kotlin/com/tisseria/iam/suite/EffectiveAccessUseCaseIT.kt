package com.tisseria.iam.suite

import com.tisseria.iam.tester.EffectiveAccessTester
import com.tisseria.iam.tester.integration.EffectiveAccessIntegrationTester
import com.tisseria.iam.testutil.annotation.IntegrationTest
import com.tisseria.iam.usecase.EffectiveAccessUseCase
import org.springframework.beans.factory.annotation.Autowired

@IntegrationTest
class EffectiveAccessUseCaseIT : EffectiveAccessUseCase() {

  @Autowired
  private lateinit var integrationTester: EffectiveAccessIntegrationTester

  override val tester: EffectiveAccessTester
    get() = integrationTester
}
