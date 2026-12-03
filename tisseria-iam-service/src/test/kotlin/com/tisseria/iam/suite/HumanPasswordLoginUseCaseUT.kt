package com.tisseria.iam.suite

import com.tisseria.iam.tester.HumanPasswordLoginTester
import com.tisseria.iam.tester.unit.HumanPasswordLoginUnitTester
import com.tisseria.iam.usecase.HumanPasswordLoginUseCase

class HumanPasswordLoginUseCaseUT : HumanPasswordLoginUseCase() {
  override val tester: HumanPasswordLoginTester = HumanPasswordLoginUnitTester()
}
