package com.tisseria.iam.config

import com.tisseria.iam.tester.integration.AuthenticationContextIntegrationTester
import com.tisseria.iam.tester.integration.EffectiveAccessIntegrationTester
import com.tisseria.iam.tester.integration.GatewayInternalIntegrationTester
import com.tisseria.iam.tester.integration.HumanPasswordLoginIntegrationTester
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Import

@TestConfiguration
@Import(
    AuthenticationContextIntegrationTester::class,
    EffectiveAccessIntegrationTester::class,
    GatewayInternalIntegrationTester::class,
    HumanPasswordLoginIntegrationTester::class,
    IntegrationJwtTestConfiguration::class,
    AuthenticationFixtureConfiguration::class,
)
class IntegrationTestAutoConfiguration