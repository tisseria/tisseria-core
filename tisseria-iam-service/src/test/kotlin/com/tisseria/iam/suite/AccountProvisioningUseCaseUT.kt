package com.tisseria.iam.suite

import com.tisseria.iam.tester.AccountProvisioningTester
import com.tisseria.iam.tester.unit.AccountProvisioningUnitTester
import com.tisseria.iam.usecase.AccountProvisioningUseCase

class AccountProvisioningUseCaseUT : AccountProvisioningUseCase() {
  override val tester: AccountProvisioningTester = AccountProvisioningUnitTester()
}
