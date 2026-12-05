package com.tisseria.iam.suite

import com.tisseria.iam.tester.SessionLifecycleTester
import com.tisseria.iam.tester.unit.SessionLifecycleUnitTester
import com.tisseria.iam.usecase.SessionLifecycleUseCase

class SessionLifecycleUseCaseUT : SessionLifecycleUseCase() {
  override val tester: SessionLifecycleTester = SessionLifecycleUnitTester()
}
