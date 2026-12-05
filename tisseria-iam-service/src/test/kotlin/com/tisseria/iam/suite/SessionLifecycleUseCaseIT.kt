package com.tisseria.iam.suite

import com.tisseria.iam.tester.SessionLifecycleTester
import com.tisseria.iam.tester.integration.SessionLifecycleIntegrationTester
import com.tisseria.iam.testutil.annotation.IntegrationTest
import com.tisseria.iam.usecase.SessionLifecycleUseCase
import org.springframework.beans.factory.annotation.Autowired

@IntegrationTest
class SessionLifecycleUseCaseIT : SessionLifecycleUseCase() {
  @Autowired
  private lateinit var integrationTester: SessionLifecycleIntegrationTester

  override val tester: SessionLifecycleTester
    get() = integrationTester
}
