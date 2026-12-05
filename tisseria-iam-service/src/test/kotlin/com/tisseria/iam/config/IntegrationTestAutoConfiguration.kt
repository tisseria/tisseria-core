package com.tisseria.iam.config

import com.tisseria.iam.tester.integration.AccountProvisioningIntegrationTester
import com.tisseria.iam.tester.integration.AuthenticationContextIntegrationTester
import com.tisseria.iam.tester.integration.MembershipIntegrationTester
import com.tisseria.iam.tester.integration.EffectiveAccessIntegrationTester
import com.tisseria.iam.tester.integration.GatewayInternalIntegrationTester
import com.tisseria.iam.tester.integration.HumanPasswordLoginIntegrationTester
import com.tisseria.iam.tester.integration.SessionLifecycleIntegrationTester
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Import

@TestConfiguration
@Import(
    AccountProvisioningIntegrationTester::class,
    AuthenticationContextIntegrationTester::class,
    MembershipIntegrationTester::class,
    EffectiveAccessIntegrationTester::class,
    GatewayInternalIntegrationTester::class,
    HumanPasswordLoginIntegrationTester::class,
    SessionLifecycleIntegrationTester::class,
    IntegrationJwtTestConfiguration::class,
    AuthenticationFixtureConfiguration::class,
)
class IntegrationTestAutoConfiguration