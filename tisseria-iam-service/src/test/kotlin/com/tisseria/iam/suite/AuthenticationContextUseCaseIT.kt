package com.tisseria.iam.suite

import com.tisseria.iam.tester.AuthenticationContextTester
import com.tisseria.iam.tester.integration.AuthenticationContextIntegrationTester
import com.tisseria.iam.testutil.annotation.IntegrationTest
import com.tisseria.iam.usecase.AuthenticationContextUseCase
import org.springframework.beans.factory.annotation.Autowired

@IntegrationTest
class AuthenticationContextUseCaseIT : AuthenticationContextUseCase() {

    @Autowired
    private lateinit var integrationTester: AuthenticationContextIntegrationTester

    override val tester: AuthenticationContextTester
        get() = integrationTester
}