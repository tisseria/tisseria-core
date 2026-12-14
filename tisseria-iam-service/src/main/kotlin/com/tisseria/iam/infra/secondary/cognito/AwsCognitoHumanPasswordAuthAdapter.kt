package com.tisseria.iam.infra.secondary.cognito

import com.tisseria.iam.domain.exception.AuthenticationFailures
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.ChallengeParameters
import com.tisseria.iam.domain.model.ChallengeResponse
import com.tisseria.iam.domain.model.ChallengeSession
import com.tisseria.iam.domain.model.HumanLoginClientConfig
import com.tisseria.iam.domain.model.HumanLoginTokens
import com.tisseria.iam.domain.spi.IdentityProviderPort
import com.tisseria.iam.domain.spi.model.HumanAuthAttributes
import com.tisseria.iam.domain.spi.model.PasswordResetDispatch
import com.tisseria.iam.domain.spi.model.ProviderOutcome
import com.tisseria.iam.domain.spi.model.SoftwareTokenAssociation
import com.tisseria.iam.infra.security.CognitoSecretHash
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import software.amazon.awssdk.services.cognitoidentityprovider.CognitoIdentityProviderClient
import software.amazon.awssdk.services.cognitoidentityprovider.model.AttributeType
import software.amazon.awssdk.services.cognitoidentityprovider.model.AuthFlowType
import software.amazon.awssdk.services.cognitoidentityprovider.model.AuthenticationResultType
import software.amazon.awssdk.services.cognitoidentityprovider.model.ChallengeNameType
import software.amazon.awssdk.services.cognitoidentityprovider.model.CognitoIdentityProviderException
import software.amazon.awssdk.services.cognitoidentityprovider.model.InvalidParameterException
import software.amazon.awssdk.services.cognitoidentityprovider.model.MessageActionType
import software.amazon.awssdk.services.cognitoidentityprovider.model.UserNotFoundException

@Component
class AwsCognitoHumanPasswordAuthAdapter(
  private val cognito: CognitoIdentityProviderClient,
) : IdentityProviderPort {

  override fun authenticate(
    client: HumanLoginClientConfig,
    username: String,
    password: String,
  ): ProviderOutcome =
    call(CognitoOperation.LOGIN) {
      val authParameters = passwordAuthParameters(client, username, password)
      val authAttempt =
        adminPasswordAuth(client, authParameters)
          ?: initiatePasswordAuth(client, authParameters)
      outcomeFrom(authAttempt)
    }

  override fun refresh(
    client: HumanLoginClientConfig,
    username: String,
    refreshToken: String,
  ): HumanLoginTokens =
    call(CognitoOperation.REFRESH) {
      val parameters =
        mapOf(
          "REFRESH_TOKEN" to refreshToken,
          "SECRET_HASH" to secretHash(client, username),
        )
      val attempt = adminRefresh(client, parameters) ?: initiateRefresh(client, parameters)
      tokensFromResult(attempt.authenticationResult)
    }

  override fun respond(
    client: HumanLoginClientConfig,
    session: ChallengeSession,
    response: ChallengeResponse,
  ): ProviderOutcome =
    call(CognitoOperation.CHALLENGE) {
      val parameter = CognitoChallengeMapper.responseParameter(session.providerChallengeName)
        ?: throw AuthenticationFailures.exception(IamErrorCode.UNSUPPORTED_CHALLENGE)
      val value =
        when (response) {
          is ChallengeResponse.PasswordChange -> response.newPassword
          is ChallengeResponse.VerificationCode -> response.code
          is ChallengeResponse.MfaSelection -> response.method
        }
      val challengeResponses =
        mapOf(
          "USERNAME" to session.username,
          parameter to value,
          "SECRET_HASH" to secretHash(client, session.username),
        )
      val attempt =
        respondAdmin(client, session.providerChallengeName, session.providerSession, challengeResponses)
          ?: respondUser(client, session.providerChallengeName, session.providerSession, challengeResponses)
      outcomeFrom(attempt)
    }

  override fun associateSoftwareToken(
    client: HumanLoginClientConfig,
    session: ChallengeSession,
  ): SoftwareTokenAssociation =
    call(CognitoOperation.MFA) {
      val response =
        cognito.associateSoftwareToken { request ->
          request.session(session.providerSession)
        }
      SoftwareTokenAssociation(
        secretCode = response.secretCode().orEmpty(),
        providerSession = response.session().orEmpty(),
      )
    }

  override fun verifySoftwareToken(
    client: HumanLoginClientConfig,
    session: ChallengeSession,
    code: String,
  ): String =
    call(CognitoOperation.MFA) {
      cognito.verifySoftwareToken { request ->
        request.session(session.providerSession).userCode(code)
      }.session().orEmpty()
    }

  override fun completeSoftwareTokenSetup(
    client: HumanLoginClientConfig,
    session: ChallengeSession,
  ): ProviderOutcome =
    call(CognitoOperation.MFA) {
      val challengeResponses =
        mapOf(
          "USERNAME" to session.username,
          "SECRET_HASH" to secretHash(client, session.username),
        )
      val attempt =
        respondAdmin(client, "MFA_SETUP", session.providerSession, challengeResponses)
          ?: respondUser(client, "MFA_SETUP", session.providerSession, challengeResponses)
      outcomeFrom(attempt)
    }

  override fun beginTotpEnrollment(accessToken: String): SoftwareTokenAssociation =
    call(CognitoOperation.MFA) {
      val response =
        cognito.associateSoftwareToken { request ->
          request.accessToken(accessToken)
        }
      SoftwareTokenAssociation(secretCode = response.secretCode().orEmpty(), providerSession = response.session().orEmpty())
    }

  override fun confirmTotpEnrollment(accessToken: String, code: String) {
    call(CognitoOperation.MFA) {
      cognito.verifySoftwareToken { request ->
        request.accessToken(accessToken).userCode(code)
      }
      cognito.setUserMFAPreference { request ->
        request.accessToken(accessToken).softwareTokenMfaSettings { settings ->
          settings.enabled(true).preferredMfa(true)
        }
      }
    }
  }

  override fun requestPasswordReset(client: HumanLoginClientConfig, username: String): PasswordResetDispatch =
    try {
      cognito.forgotPassword { request ->
        request.clientId(client.clientId).username(username).secretHash(secretHash(client, username))
      }
      PasswordResetDispatch.ACCEPTED
    } catch (ex: UserNotFoundException) {
      PasswordResetDispatch.UNKNOWN_ACCOUNT
    } catch (ex: CognitoIdentityProviderException) {
      throw reject(CognitoOperation.FORGOT, ex)
    }

  override fun confirmPasswordReset(
    client: HumanLoginClientConfig,
    username: String,
    code: String,
    newPassword: String,
  ) {
    call(CognitoOperation.CONFIRM) {
      cognito.confirmForgotPassword { request ->
        request
          .clientId(client.clientId)
          .username(username)
          .confirmationCode(code)
          .password(newPassword)
          .secretHash(secretHash(client, username))
      }
    }
  }

  override fun setPermanentPassword(client: HumanLoginClientConfig, username: String, password: String) {
    call(CognitoOperation.PROVISION) {
      cognito.adminSetUserPassword { request ->
        request.userPoolId(client.userPoolId).username(username).password(password).permanent(true)
      }
    }
  }

  override fun revokeSessions(userPoolId: String, username: String) {
    try {
      cognito.adminUserGlobalSignOut { request ->
        request.userPoolId(userPoolId).username(username)
      }
    } catch (ex: UserNotFoundException) {
      log.debug("cognito.revoke.user_missing username={}", username)
      return
    } catch (ex: CognitoIdentityProviderException) {
      throw reject(CognitoOperation.REVOKE, ex)
    }
  }

  override fun provisionPermanentUser(
    client: HumanLoginClientConfig,
    username: String,
    password: String,
    email: String,
  ) {
    createUser(client, username, password, email)
    try {
      setPermanentPassword(client, username, password)
    } catch (ex: IamException) {
      log.warn("cognito.provision.rolled_back username={}", username)
      deleteUserQuietly(client, username)
      throw ex
    }
  }

  override fun openHumanIdentity(
    client: HumanLoginClientConfig,
    username: String,
    password: String,
    email: String,
  ): String {
    val created =
      call(CognitoOperation.PROVISION) {
        cognito.adminCreateUser { request ->
          request
            .userPoolId(client.userPoolId)
            .username(username)
            .temporaryPassword(password)
            .messageAction(MessageActionType.SUPPRESS)
            .userAttributes(AttributeType.builder().name("email").value(email).build())
        }
      }
    val subject = created.user()?.attributes()?.firstOrNull { it.name() == "sub" }?.value()?.trim().orEmpty()
    if (subject.isEmpty()) {
      deleteUserQuietly(client, username)
      throw AuthenticationFailures.exception(IamErrorCode.IDENTITY_PROVIDER_ERROR)
    }
    try {
      setPermanentPassword(client, username, password)
    } catch (ex: IamException) {
      log.warn("cognito.provision.rolled_back username={}", username)
      deleteUserQuietly(client, username)
      throw ex
    }
    return subject
  }

  override fun provisionTemporaryUser(
    client: HumanLoginClientConfig,
    username: String,
    password: String,
    email: String,
  ) {
    createUser(client, username, password, email)
  }

  override fun deleteProvisionedUser(client: HumanLoginClientConfig, username: String) {
    deleteUserQuietly(client, username)
  }

  override fun resolveHumanSubject(client: HumanLoginClientConfig, loginUsername: String): String? =
    try {
      cognito.adminGetUser { request ->
        request.userPoolId(client.userPoolId).username(loginUsername.trim())
      }.userAttributes().firstOrNull { it.name() == "sub" }?.value()?.trim()?.takeIf { it.isNotEmpty() }
    } catch (_: UserNotFoundException) {
      null
    } catch (ex: CognitoIdentityProviderException) {
      throw reject(CognitoOperation.PROVISION, ex)
    }

  override fun humanAuthAttributes(client: HumanLoginClientConfig, loginUsername: String): HumanAuthAttributes? =
    try {
      val attributes =
        cognito.adminGetUser { request ->
          request.userPoolId(client.userPoolId).username(loginUsername.trim())
        }.userAttributes()
      val verified =
        attributes.firstOrNull { it.name() == "email_verified" }?.value()?.trim()?.lowercase() == "true"
      HumanAuthAttributes(emailVerified = verified, email = attribute(attributes, "email"))
    } catch (_: UserNotFoundException) {
      null
    } catch (ex: CognitoIdentityProviderException) {
      throw reject(CognitoOperation.PROVISION, ex)
    }

  override fun humanContactBySubject(client: HumanLoginClientConfig, subject: String): HumanAuthAttributes? {
    val sub = subject.trim()
    if (!sub.matches(SUBJECT)) return null
    return try {
      val user =
        cognito.listUsers { request ->
          request.userPoolId(client.userPoolId).filter("sub = \"$sub\"").limit(1)
        }.users().firstOrNull() ?: return null
      val attributes = user.attributes()
      val emailVerified = attribute(attributes, "email_verified")?.lowercase()
      val phoneVerified = attribute(attributes, "phone_number_verified")?.lowercase()
      HumanAuthAttributes(
        emailVerified = emailVerified?.let { it == "true" },
        email = attribute(attributes, "email")?.lowercase(),
        phoneNumber = attribute(attributes, "phone_number"),
        phoneVerified = phoneVerified?.let { it == "true" },
      )
    } catch (ex: CognitoIdentityProviderException) {
      log.warn("cognito.contact.lookup_failed")
      null
    }
  }

  override fun sendEmailAttributeCode(accessToken: String) {
    call(CognitoOperation.EMAIL) {
      cognito.getUserAttributeVerificationCode { request ->
        request.accessToken(accessToken).attributeName("email")
      }
    }
  }

  override fun confirmEmailAttribute(accessToken: String, code: String) {
    call(CognitoOperation.EMAIL) {
      cognito.verifyUserAttribute { request ->
        request.accessToken(accessToken).attributeName("email").code(code)
      }
    }
  }

  private fun createUser(
    client: HumanLoginClientConfig,
    username: String,
    password: String,
    email: String,
  ) {
    call(CognitoOperation.PROVISION) {
      cognito.adminCreateUser { request ->
        request
          .userPoolId(client.userPoolId)
          .username(username)
          .temporaryPassword(password)
          .messageAction(MessageActionType.SUPPRESS)
          .userAttributes(AttributeType.builder().name("email").value(email).build())
      }
    }
  }

  private fun deleteUserQuietly(client: HumanLoginClientConfig, username: String) {
    try {
      cognito.adminDeleteUser { request ->
        request.userPoolId(client.userPoolId).username(username)
      }
    } catch (ex: CognitoIdentityProviderException) {
      log.error("cognito.provision.rollback_failed username={} awsError={}", username, awsError(ex), ex)
      throw AuthenticationFailures.exception(IamErrorCode.IDENTITY_PROVIDER_ERROR)
    }
  }

  private fun outcomeFrom(attempt: AuthAttempt): ProviderOutcome {
    val challenge = attempt.challengeName
    if (challenge != null && challenge.isNotBlank()) {
      val session = attempt.session ?: throw AuthenticationFailures.exception(IamErrorCode.IDENTITY_PROVIDER_ERROR)
      return ProviderOutcome.Challenge(
        type = CognitoChallengeMapper.toType(challenge),
        providerChallengeName = challenge,
        providerSession = session,
        parameters = ChallengeParameters(destination = attempt.destination),
      )
    }
    return ProviderOutcome.Authenticated(tokensFromResult(attempt.authenticationResult))
  }

  private fun passwordAuthParameters(
    client: HumanLoginClientConfig,
    username: String,
    password: String,
  ) = mapOf(
    "USERNAME" to username,
    "PASSWORD" to password,
    "SECRET_HASH" to secretHash(client, username),
  )

  private fun secretHash(client: HumanLoginClientConfig, username: String): String =
    CognitoSecretHash.forUser(client.clientId, client.clientSecret, username)

  private fun tokensFromResult(result: AuthenticationResultType?): HumanLoginTokens {
    val authResult = result ?: throw AuthenticationFailures.exception(IamErrorCode.INVALID_CREDENTIALS)
    val accessToken = authResult.accessToken() ?: throw AuthenticationFailures.exception(IamErrorCode.INVALID_CREDENTIALS)
    return HumanLoginTokens(
      accessToken = accessToken,
      tokenType = authResult.tokenType() ?: "Bearer",
      expiresInSeconds = authResult.expiresIn() ?: 0,
      refreshToken = authResult.refreshToken(),
    )
  }

  private fun adminPasswordAuth(
    client: HumanLoginClientConfig,
    authParameters: Map<String, String>,
  ): AuthAttempt? =
    try {
      val response =
        cognito.adminInitiateAuth { request ->
          request
            .userPoolId(client.userPoolId)
            .clientId(client.clientId)
            .authFlow(AuthFlowType.ADMIN_USER_PASSWORD_AUTH)
            .authParameters(authParameters)
        }
      AuthAttempt(response.challengeName()?.toString(), response.session(), response.authenticationResult(), null)
    } catch (ex: InvalidParameterException) {
      if (ex.message?.contains("Auth flow not enabled", ignoreCase = true) == true) {
        log.debug("cognito.login.admin_flow_unavailable")
        null
      } else {
        throw ex
      }
    }

  private fun adminRefresh(
    client: HumanLoginClientConfig,
    authParameters: Map<String, String>,
  ): AuthAttempt? =
    try {
      val response =
        cognito.adminInitiateAuth { request ->
          request
            .userPoolId(client.userPoolId)
            .clientId(client.clientId)
            .authFlow(AuthFlowType.REFRESH_TOKEN_AUTH)
            .authParameters(authParameters)
        }
      AuthAttempt(response.challengeName()?.toString(), response.session(), response.authenticationResult(), null)
    } catch (ex: InvalidParameterException) {
      if (ex.message?.contains("Auth flow not enabled", ignoreCase = true) == true) {
        log.debug("cognito.refresh.admin_flow_unavailable")
        null
      } else {
        throw ex
      }
    }

  private fun initiateRefresh(
    client: HumanLoginClientConfig,
    authParameters: Map<String, String>,
  ): AuthAttempt {
    val response =
      cognito.initiateAuth { request ->
        request.clientId(client.clientId).authFlow(AuthFlowType.REFRESH_TOKEN_AUTH).authParameters(authParameters)
      }
    return AuthAttempt(response.challengeName()?.toString(), response.session(), response.authenticationResult(), null)
  }

  private fun initiatePasswordAuth(
    client: HumanLoginClientConfig,
    authParameters: Map<String, String>,
  ): AuthAttempt {
    val response =
      cognito.initiateAuth { request ->
        request.clientId(client.clientId).authFlow(AuthFlowType.USER_PASSWORD_AUTH).authParameters(authParameters)
      }
    return AuthAttempt(response.challengeName()?.toString(), response.session(), response.authenticationResult(), null)
  }

  private fun respondAdmin(
    client: HumanLoginClientConfig,
    challengeName: String,
    session: String,
    challengeResponses: Map<String, String>,
  ): AuthAttempt? =
    try {
      val response =
        cognito.adminRespondToAuthChallenge { request ->
          request
            .userPoolId(client.userPoolId)
            .clientId(client.clientId)
            .challengeName(challengeNameOf(challengeName))
            .session(session)
            .challengeResponses(challengeResponses)
        }
      AuthAttempt(response.challengeName()?.toString(), response.session(), response.authenticationResult(), null)
    } catch (ex: InvalidParameterException) {
      log.debug("cognito.challenge.admin_respond_unavailable awsError={}", awsError(ex))
      null
    }

  private fun respondUser(
    client: HumanLoginClientConfig,
    challengeName: String,
    session: String,
    challengeResponses: Map<String, String>,
  ): AuthAttempt {
    val response =
      cognito.respondToAuthChallenge { request ->
        request
          .clientId(client.clientId)
          .challengeName(challengeNameOf(challengeName))
          .session(session)
          .challengeResponses(challengeResponses)
      }
    return AuthAttempt(response.challengeName()?.toString(), response.session(), response.authenticationResult(), null)
  }

  private fun challengeNameOf(name: String): ChallengeNameType = ChallengeNameType.fromValue(name)

  private fun <T> call(operation: CognitoOperation, block: () -> T): T =
    try {
      block()
    } catch (ex: IamException) {
      throw ex
    } catch (ex: CognitoIdentityProviderException) {
      throw reject(operation, ex)
    } catch (ex: RuntimeException) {
      log.error("cognito.call.failed operation={} mapped={}", operation, IamErrorCode.IDENTITY_PROVIDER_ERROR, ex)
      throw AuthenticationFailures.exception(IamErrorCode.IDENTITY_PROVIDER_ERROR)
    }

  private fun reject(operation: CognitoOperation, ex: CognitoIdentityProviderException): IamException {
    val mapped = CognitoErrorMapper.toIamException(ex, operation)
    val awsError = awsError(ex)
    if (mapped.code == IamErrorCode.IDENTITY_PROVIDER_ERROR) {
      log.error("cognito.call.failed operation={} awsError={} mapped={}", operation, awsError, mapped.code, ex)
    } else {
      log.warn("cognito.call.rejected operation={} awsError={} mapped={}", operation, awsError, mapped.code)
    }
    return mapped
  }

  private fun awsError(ex: CognitoIdentityProviderException): String =
    ex.awsErrorDetails()?.errorCode() ?: ex.javaClass.simpleName

  private fun attribute(attributes: List<AttributeType>, name: String): String? =
    attributes.firstOrNull { it.name() == name }?.value()?.trim()?.takeIf { it.isNotEmpty() }

  companion object {
    private val log = LoggerFactory.getLogger(AwsCognitoHumanPasswordAuthAdapter::class.java)
    private val SUBJECT = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
  }

  private data class AuthAttempt(
    val challengeName: String?,
    val session: String?,
    val authenticationResult: AuthenticationResultType?,
    val destination: String?,
  )
}
