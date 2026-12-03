package com.tisseria.iam.suite

import com.tisseria.iam.tester.AuthenticationContextTester
import com.tisseria.iam.tester.unit.AuthenticationContextUnitTester
import com.tisseria.iam.usecase.AuthenticationContextUseCase

class AuthenticationContextUseCaseUT : AuthenticationContextUseCase() {
    override val tester: AuthenticationContextTester = AuthenticationContextUnitTester()
}