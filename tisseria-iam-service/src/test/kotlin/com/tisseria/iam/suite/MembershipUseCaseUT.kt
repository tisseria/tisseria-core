package com.tisseria.iam.suite

import com.tisseria.iam.tester.MembershipTester
import com.tisseria.iam.tester.unit.MembershipUnitTester
import com.tisseria.iam.usecase.MembershipUseCase

class MembershipUseCaseUT : MembershipUseCase() {
  override val tester: MembershipTester = MembershipUnitTester()
}
