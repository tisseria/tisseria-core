package com.tisseria.iam.suite

import com.tisseria.iam.tester.AuthenticationContextHttpTester
import com.tisseria.iam.tester.integration.AuthenticationContextIntegrationTester
import com.tisseria.iam.testutil.annotation.IntegrationTest
import com.tisseria.iam.usecase.AuthenticationContextTransportUseCase
import org.springframework.beans.factory.annotation.Autowired

@IntegrationTest
class AuthenticationContextTransportUseCaseIT : AuthenticationContextTransportUseCase() {

  @Autowired
  private lateinit var integrationTester: AuthenticationContextIntegrationTester

  override val httpTester: AuthenticationContextHttpTester
    get() = integrationTester
}