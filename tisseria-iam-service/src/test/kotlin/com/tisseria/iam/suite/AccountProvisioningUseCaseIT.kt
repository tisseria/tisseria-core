package com.tisseria.iam.suite

import com.tisseria.iam.tester.AccountProvisioningTester
import com.tisseria.iam.tester.integration.AccountProvisioningIntegrationTester
import com.tisseria.iam.testutil.annotation.IntegrationTest
import com.tisseria.iam.usecase.AccountProvisioningUseCase
import org.springframework.beans.factory.annotation.Autowired

@IntegrationTest
class AccountProvisioningUseCaseIT : AccountProvisioningUseCase() {
  @Autowired
  private lateinit var integrationTester: AccountProvisioningIntegrationTester

  override val tester: AccountProvisioningTester
    get() = integrationTester
}
