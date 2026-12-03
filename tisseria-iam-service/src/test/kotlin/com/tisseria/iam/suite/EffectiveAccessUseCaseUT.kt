package com.tisseria.iam.suite

import com.tisseria.iam.tester.EffectiveAccessTester
import com.tisseria.iam.tester.unit.EffectiveAccessUnitTester
import com.tisseria.iam.usecase.EffectiveAccessUseCase

class EffectiveAccessUseCaseUT : EffectiveAccessUseCase() {
  override val tester: EffectiveAccessTester = EffectiveAccessUnitTester()
}
