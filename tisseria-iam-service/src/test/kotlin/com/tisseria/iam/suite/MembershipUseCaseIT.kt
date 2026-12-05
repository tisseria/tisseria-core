package com.tisseria.iam.suite

import com.tisseria.iam.tester.MembershipTester
import com.tisseria.iam.tester.integration.MembershipIntegrationTester
import com.tisseria.iam.testutil.annotation.IntegrationTest
import com.tisseria.iam.usecase.MembershipUseCase
import org.springframework.beans.factory.annotation.Autowired

@IntegrationTest
class MembershipUseCaseIT : MembershipUseCase() {

  @Autowired
  private lateinit var integrationTester: MembershipIntegrationTester

  override val tester: MembershipTester
    get() = integrationTester
}
