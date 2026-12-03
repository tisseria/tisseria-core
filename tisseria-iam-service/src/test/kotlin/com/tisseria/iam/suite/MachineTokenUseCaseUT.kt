package com.tisseria.iam.suite

import com.tisseria.iam.tester.MachineTokenTester
import com.tisseria.iam.tester.unit.MachineTokenUnitTester
import com.tisseria.iam.usecase.MachineTokenUseCase

class MachineTokenUseCaseUT : MachineTokenUseCase() {
  override val tester: MachineTokenTester = MachineTokenUnitTester()
}