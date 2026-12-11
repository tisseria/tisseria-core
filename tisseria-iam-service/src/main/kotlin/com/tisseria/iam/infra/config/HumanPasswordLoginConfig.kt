package com.tisseria.iam.infra.config

import com.tisseria.iam.application.workflow.AccountAccessGuard
import com.tisseria.iam.application.workflow.AccountSecurityService
import com.tisseria.iam.application.workflow.AuthenticationChallengeManager
import com.tisseria.iam.application.workflow.AuthenticationOrchestrator
import com.tisseria.iam.application.workflow.MembershipActivationService
import com.tisseria.iam.application.workflow.AuthenticationPolicyEvaluator
import com.tisseria.iam.application.workflow.ChallengeHandlerRegistry
import com.tisseria.iam.application.workflow.MfaEnrollmentService
import com.tisseria.iam.application.workflow.PasswordRecoveryService
import com.tisseria.iam.application.workflow.ProviderOutcomeInterpreter
import com.tisseria.iam.application.workflow.UserProvisioningService
import com.tisseria.iam.application.workflow.challenge.MfaSelectionHandler
import com.tisseria.iam.application.workflow.challenge.MfaSetupHandler
import com.tisseria.iam.application.workflow.challenge.PasswordChangeHandler
import com.tisseria.iam.application.workflow.challenge.VerificationCodeHandler
import com.tisseria.iam.domain.api.AccountSecurityApi
import com.tisseria.iam.domain.api.HumanPasswordLoginApi
import com.tisseria.iam.domain.api.MfaEnrollmentApi
import com.tisseria.iam.domain.api.PasswordRecoveryApi
import com.tisseria.iam.domain.api.UserProvisioningApi
import com.tisseria.iam.domain.model.AuthenticationPolicy
import com.tisseria.iam.domain.model.ChallengeType
import com.tisseria.iam.domain.spi.AccountSecurityStatePort
import com.tisseria.iam.domain.spi.ChallengeSessionPort
import com.tisseria.iam.domain.spi.HumanLoginClientRegistrySpi
import com.tisseria.iam.domain.spi.IdentityProviderPort
import com.tisseria.iam.domain.spi.MembershipRepositorySpi
import java.time.Clock
import org.slf4j.LoggerFactory
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider
import software.amazon.awssdk.regions.Region
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient

@Configuration
@EnableConfigurationProperties(AuthenticationProperties::class)
class HumanPasswordLoginConfig {

  @Bean
  fun cognitoIdentityProviderClient(properties: CognitoProperties): CognitoIdentityProviderClient =
    CognitoIdentityProviderClient.builder()
      .region(Region.of(properties.region))
      .credentialsProvider(DefaultCredentialsProvider.create())
      .build()

  @Bean
  @ConditionalOnMissingBean(Clock::class)
  fun authenticationClock(): Clock = Clock.systemUTC()

  @Bean
  fun authenticationPolicy(properties: AuthenticationProperties): AuthenticationPolicy {
    val policy =
      AuthenticationPolicy(
        forcePasswordChangeOnCreation = properties.policy.forcePasswordChangeOnCreation,
        forcePasswordChangeOnCompromise = properties.policy.forcePasswordChangeOnCompromise,
        enabledChallenges = properties.policy.enabledChallenges,
      )
    log.info(
      "auth.policy.loaded backend={} ttl={} maxAttempts={} forcePasswordChangeOnCreation={} forcePasswordChangeOnCompromise={} enabledChallenges={}",
      properties.session.backend,
      properties.session.ttl,
      properties.session.maxAttempts,
      policy.forcePasswordChangeOnCreation,
      policy.forcePasswordChangeOnCompromise,
      policy.enabledChallenges,
    )
    return policy
  }

  @Bean
  fun accountAccessGuard(state: AccountSecurityStatePort): AccountAccessGuard = AccountAccessGuard(state)

  @Bean
  fun providerOutcomeInterpreter(identities: IdentityProviderPort): ProviderOutcomeInterpreter =
    ProviderOutcomeInterpreter(identities)

  @Bean
  fun authenticationPolicyEvaluator(policy: AuthenticationPolicy): AuthenticationPolicyEvaluator =
    AuthenticationPolicyEvaluator(policy)

  @Bean
  fun challengeHandlerRegistry(
    identities: IdentityProviderPort,
    interpreter: ProviderOutcomeInterpreter,
    accessGuard: AccountAccessGuard,
    policy: AuthenticationPolicy,
    clock: Clock,
  ): ChallengeHandlerRegistry =
    ChallengeHandlerRegistry(
      listOf(
        PasswordChangeHandler(identities, interpreter, accessGuard, clock),
        VerificationCodeHandler(ChallengeType.SMS_OTP_REQUIRED, identities, interpreter),
        VerificationCodeHandler(ChallengeType.EMAIL_OTP_REQUIRED, identities, interpreter),
        VerificationCodeHandler(ChallengeType.SMS_MFA_REQUIRED, identities, interpreter),
        VerificationCodeHandler(ChallengeType.TOTP_MFA_REQUIRED, identities, interpreter),
        MfaSelectionHandler(identities, interpreter, policy),
        MfaSetupHandler(identities, interpreter),
      ),
    )

  @Bean
  fun authenticationChallengeManager(
    sessions: ChallengeSessionPort,
    registry: ChallengeHandlerRegistry,
    evaluator: AuthenticationPolicyEvaluator,
    policy: AuthenticationPolicy,
    clock: Clock,
    properties: AuthenticationProperties,
  ): AuthenticationChallengeManager =
    AuthenticationChallengeManager(
      sessions = sessions,
      registry = registry,
      evaluator = evaluator,
      policy = policy,
      clock = clock,
      maxAttempts = properties.session.maxAttempts,
    )

  @Bean
  fun membershipActivationService(
    memberships: MembershipRepositorySpi,
    identities: IdentityProviderPort,
    loginClients: HumanLoginClientRegistrySpi,
    clock: Clock,
  ): MembershipActivationService = MembershipActivationService(memberships, identities, loginClients, clock)

  @Bean
  fun humanPasswordLoginApi(
    loginClientRegistry: HumanLoginClientRegistrySpi,
    identities: IdentityProviderPort,
    sessions: ChallengeSessionPort,
    interpreter: ProviderOutcomeInterpreter,
    evaluator: AuthenticationPolicyEvaluator,
    manager: AuthenticationChallengeManager,
    accessGuard: AccountAccessGuard,
    activation: MembershipActivationService,
    policy: AuthenticationPolicy,
    clock: Clock,
    properties: AuthenticationProperties,
  ): HumanPasswordLoginApi =
    AuthenticationOrchestrator(
      loginClientRegistry = loginClientRegistry,
      identities = identities,
      sessions = sessions,
      interpreter = interpreter,
      evaluator = evaluator,
      manager = manager,
      accessGuard = accessGuard,
      activation = activation,
      policy = policy,
      clock = clock,
      sessionTtl = properties.session.ttl,
    )

  @Bean
  fun passwordRecoveryApi(
    loginClientRegistry: HumanLoginClientRegistrySpi,
    identities: IdentityProviderPort,
    accessGuard: AccountAccessGuard,
    clock: Clock,
  ): PasswordRecoveryApi =
    PasswordRecoveryService(
      loginClientRegistry = loginClientRegistry,
      identities = identities,
      accessGuard = accessGuard,
      clock = clock,
    )

  @Bean
  fun mfaEnrollmentApi(identities: IdentityProviderPort): MfaEnrollmentApi = MfaEnrollmentService(identities)

  @Bean
  fun accountSecurityApi(
    state: AccountSecurityStatePort,
    identities: IdentityProviderPort,
    accessGuard: AccountAccessGuard,
    cognitoProperties: CognitoProperties,
    clock: Clock,
  ): AccountSecurityApi =
    AccountSecurityService(
      state = state,
      identities = identities,
      accessGuard = accessGuard,
      userPoolId = cognitoProperties.userPoolId,
      clock = clock,
    )

  @Bean
  fun userProvisioningApi(
    loginClientRegistry: HumanLoginClientRegistrySpi,
    identities: IdentityProviderPort,
    policy: AuthenticationPolicy,
  ): UserProvisioningApi =
    UserProvisioningService(
      loginClientRegistry = loginClientRegistry,
      identities = identities,
      policy = policy,
    )

  companion object {
    private val log = LoggerFactory.getLogger(HumanPasswordLoginConfig::class.java)
  }
}
