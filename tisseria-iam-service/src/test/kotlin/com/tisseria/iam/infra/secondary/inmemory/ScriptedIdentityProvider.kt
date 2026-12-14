package com.tisseria.iam.infra.secondary.inmemory

import com.tisseria.iam.domain.exception.AuthenticationFailures
import com.tisseria.iam.domain.exception.IamErrorCode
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
import com.tisseria.iam.infra.secondary.cognito.CognitoChallengeMapper

class ScriptedIdentityProvider : IdentityProviderPort {
  var nextFailure: IamErrorCode? = null
  var crashNextLogin: Boolean = false
  var failNextPasswordSet: Boolean = false
  var openedIdentities: Int = 0

  private val users = linkedMapOf<String, User>()
  private val sessions = linkedMapOf<String, String>()
  private val revoked = mutableSetOf<String>()
  private var sequence = 0

  fun reset() {
    nextFailure = null
    crashNextLogin = false
    failNextPasswordSet = false
    openedIdentities = 0
    users.clear()
    sessions.clear()
    revoked.clear()
    sequence = 0
    seed("alice@tisseria.example")
    seed("temp@tisseria.example", permanent = false)
    seed("totp@tisseria.example", totpEnabled = true)
    seed("setup@tisseria.example", setupRequired = true)
    seed("select@tisseria.example", selectMfa = true, totpEnabled = true)
    seed("sms@tisseria.example", smsMfa = true)
    seed("unknown@tisseria.example", unknownChallenge = true)
    seed("cascade@tisseria.example", permanent = false, totpEnabled = true)
    seed("retry@tisseria.example", totpEnabled = true)
    seed("compromised@tisseria.example")
    seed("enroll@tisseria.example")
    seed("reset@tisseria.example")
  }

  override fun authenticate(
    client: HumanLoginClientConfig,
    username: String,
    password: String,
  ): ProviderOutcome {
    if (crashNextLogin) {
      crashNextLogin = false
      throw IllegalStateException("password=super-secret")
    }
    consumeFailure()
    val user = users[username] ?: throw AuthenticationFailures.exception(IamErrorCode.INVALID_CREDENTIALS)
    if (user.password != password) {
      throw AuthenticationFailures.exception(IamErrorCode.INVALID_CREDENTIALS)
    }
    if (user.unknownChallenge) {
      return challenge(username, "CUSTOM_CHALLENGE")
    }
    if (!user.permanent) {
      return challenge(username, "NEW_PASSWORD_REQUIRED")
    }
    if (user.setupRequired) {
      return challenge(username, "MFA_SETUP")
    }
    if (user.selectMfa) {
      return challenge(username, "SELECT_MFA_TYPE")
    }
    if (user.smsMfa) {
      return challenge(username, "SMS_MFA", destination = "***1234")
    }
    if (user.totpEnabled) {
      return challenge(username, "SOFTWARE_TOKEN_MFA")
    }
    return tokens(username)
  }

  override fun respond(
    client: HumanLoginClientConfig,
    session: ChallengeSession,
    response: ChallengeResponse,
  ): ProviderOutcome {
    val username = sessions[session.providerSession] ?: throw AuthenticationFailures.exception(IamErrorCode.CHALLENGE_INVALID_OR_EXPIRED)
    val user = users.getValue(username)
    return when (session.providerChallengeName) {
      "NEW_PASSWORD_REQUIRED" -> {
        val password = (response as? ChallengeResponse.PasswordChange)?.newPassword
          ?: throw AuthenticationFailures.exception(IamErrorCode.INVALID_CHALLENGE_RESPONSE)
        user.password = password
        user.permanent = true
        if (user.totpEnabled) challenge(username, "SOFTWARE_TOKEN_MFA") else tokens(username)
      }
      "SOFTWARE_TOKEN_MFA", "SMS_MFA", "SMS_OTP", "EMAIL_OTP" -> {
        val code = (response as? ChallengeResponse.VerificationCode)?.code
          ?: throw AuthenticationFailures.exception(IamErrorCode.INVALID_CHALLENGE_RESPONSE)
        if (code != user.totpCode) {
          throw AuthenticationFailures.exception(IamErrorCode.INVALID_CODE)
        }
        tokens(username)
      }
      "SELECT_MFA_TYPE" -> {
        val method = (response as? ChallengeResponse.MfaSelection)?.method
          ?: throw AuthenticationFailures.exception(IamErrorCode.INVALID_CHALLENGE_RESPONSE)
        when (method) {
          "SMS_MFA" -> challenge(username, "SMS_MFA", destination = "***1234")
          "SOFTWARE_TOKEN_MFA" -> challenge(username, "SOFTWARE_TOKEN_MFA")
          else -> throw AuthenticationFailures.exception(IamErrorCode.INVALID_CHALLENGE_RESPONSE)
        }
      }
      else -> throw AuthenticationFailures.exception(IamErrorCode.UNSUPPORTED_CHALLENGE)
    }
  }

  override fun associateSoftwareToken(
    client: HumanLoginClientConfig,
    session: ChallengeSession,
  ): SoftwareTokenAssociation = SoftwareTokenAssociation("TOTPSECRET", openSession(session.username))

  override fun verifySoftwareToken(
    client: HumanLoginClientConfig,
    session: ChallengeSession,
    code: String,
  ): String {
    val user = users[session.username] ?: throw AuthenticationFailures.exception(IamErrorCode.CHALLENGE_INVALID_OR_EXPIRED)
    if (code != user.totpCode) {
      throw AuthenticationFailures.exception(IamErrorCode.INVALID_CODE)
    }
    return openSession(session.username)
  }

  override fun completeSoftwareTokenSetup(
    client: HumanLoginClientConfig,
    session: ChallengeSession,
  ): ProviderOutcome {
    val user = users.getValue(session.username)
    user.totpEnabled = true
    user.setupRequired = false
    return tokens(session.username)
  }

  override fun beginTotpEnrollment(accessToken: String): SoftwareTokenAssociation {
    val username = usernameFromAccessToken(accessToken)
    users[username] ?: throw AuthenticationFailures.exception(IamErrorCode.INVALID_CREDENTIALS)
    return SoftwareTokenAssociation("TOTPSECRET", openSession(username))
  }

  override fun confirmTotpEnrollment(accessToken: String, code: String) {
    val user = users[usernameFromAccessToken(accessToken)] ?: throw AuthenticationFailures.exception(IamErrorCode.INVALID_CREDENTIALS)
    if (code != user.totpCode) {
      throw AuthenticationFailures.exception(IamErrorCode.INVALID_CODE)
    }
    user.totpEnabled = true
    user.setupRequired = false
  }

  override fun requestPasswordReset(client: HumanLoginClientConfig, username: String): PasswordResetDispatch {
    consumeFailure()
    val user = users[username] ?: return PasswordResetDispatch.UNKNOWN_ACCOUNT
    user.resetCode = "654321"
    return PasswordResetDispatch.ACCEPTED
  }

  override fun confirmPasswordReset(
    client: HumanLoginClientConfig,
    username: String,
    code: String,
    newPassword: String,
  ) {
    val user = users[username] ?: throw AuthenticationFailures.exception(IamErrorCode.INVALID_CODE)
    if (user.resetCode != code) {
      throw AuthenticationFailures.exception(IamErrorCode.INVALID_CODE)
    }
    user.password = newPassword
    user.permanent = true
    user.resetCode = null
  }

  override fun setPermanentPassword(client: HumanLoginClientConfig, username: String, password: String) {
    val user = users[username] ?: throw AuthenticationFailures.exception(IamErrorCode.IDENTITY_PROVIDER_ERROR)
    user.password = password
    user.permanent = true
  }

  override fun revokeSessions(userPoolId: String, username: String) {
    revoked += username
  }

  override fun refresh(
    client: HumanLoginClientConfig,
    username: String,
    refreshToken: String,
  ): HumanLoginTokens {
    consumeFailure()
    users[username] ?: throw AuthenticationFailures.exception(IamErrorCode.INVALID_CREDENTIALS)
    if (username in revoked || refreshToken != "refresh:$username") {
      throw AuthenticationFailures.exception(IamErrorCode.INVALID_CREDENTIALS)
    }
    return HumanLoginTokens(
      accessToken = "access:$username:${++sequence}",
      tokenType = "Bearer",
      expiresInSeconds = 3600,
      refreshToken = null,
    )
  }

  override fun provisionPermanentUser(
    client: HumanLoginClientConfig,
    username: String,
    password: String,
    email: String,
  ) {
    users[username] = User(username = username, password = password, email = email, permanent = true, emailVerified = false)
    if (failNextPasswordSet) {
      failNextPasswordSet = false
      users.remove(username)
      throw AuthenticationFailures.exception(IamErrorCode.IDENTITY_PROVIDER_ERROR)
    }
  }

  override fun provisionTemporaryUser(
    client: HumanLoginClientConfig,
    username: String,
    password: String,
    email: String,
  ) {
    users[username] = User(username = username, password = password, email = email, permanent = false, emailVerified = true)
  }

  override fun deleteProvisionedUser(client: HumanLoginClientConfig, username: String) {
    users.remove(username.trim())
  }

  fun hasUser(username: String): Boolean = users.containsKey(username.trim())

  override fun resolveHumanSubject(client: HumanLoginClientConfig, loginUsername: String): String? =
    users[loginUsername.trim()]?.let { "sub-${it.username}" }

  override fun humanAuthAttributes(client: HumanLoginClientConfig, loginUsername: String): HumanAuthAttributes? =
    users[loginUsername.trim()]?.let { HumanAuthAttributes(emailVerified = it.emailVerified, email = it.email) }

  override fun humanContactBySubject(client: HumanLoginClientConfig, subject: String): HumanAuthAttributes? =
    users.values.firstOrNull { "sub-${it.username}" == subject.trim() }?.let {
      HumanAuthAttributes(emailVerified = it.emailVerified, email = it.email)
    }

  override fun sendEmailAttributeCode(accessToken: String) {
    usernameFromAccessToken(accessToken)
  }

  override fun confirmEmailAttribute(accessToken: String, code: String) {
    val user = users.getValue(usernameFromAccessToken(accessToken))
    if (code != user.totpCode) {
      throw AuthenticationFailures.exception(IamErrorCode.INVALID_CODE)
    }
    user.emailVerified = true
  }

  override fun openHumanIdentity(
    client: HumanLoginClientConfig,
    username: String,
    password: String,
    email: String,
  ): String {
    if (users.containsKey(username)) {
      throw AuthenticationFailures.exception(IamErrorCode.IDENTITY_PROVIDER_ERROR)
    }
    users[username] = User(username = username, password = password, email = email, permanent = true, emailVerified = false)
    openedIdentities += 1
    return "sub-$username"
  }

  private fun consumeFailure() {
    val code = nextFailure ?: return
    nextFailure = null
    throw AuthenticationFailures.exception(code)
  }

  private fun challenge(username: String, name: String, destination: String? = null): ProviderOutcome =
    ProviderOutcome.Challenge(
      type = CognitoChallengeMapper.toType(name),
      providerChallengeName = name,
      providerSession = openSession(username),
      parameters = ChallengeParameters(destination = destination),
    )

  private fun openSession(username: String): String {
    val id = "ps-${++sequence}"
    sessions[id] = username
    return id
  }

  private fun tokens(username: String): ProviderOutcome =
    ProviderOutcome.Authenticated(
      HumanLoginTokens(
        accessToken = "access:$username",
        tokenType = "Bearer",
        expiresInSeconds = 3600,
        refreshToken = "refresh:$username",
      ),
    )

  private fun usernameFromAccessToken(accessToken: String): String =
    accessToken.removePrefix("access:").takeIf { accessToken.startsWith("access:") }
      ?: throw AuthenticationFailures.exception(IamErrorCode.INVALID_CREDENTIALS)

  private fun seed(
    username: String,
    permanent: Boolean = true,
    totpEnabled: Boolean = false,
    setupRequired: Boolean = false,
    selectMfa: Boolean = false,
    smsMfa: Boolean = false,
    unknownChallenge: Boolean = false,
  ) {
    users[username] =
      User(
        username = username,
        password = "secret",
        email = username,
        permanent = permanent,
        totpEnabled = totpEnabled,
        setupRequired = setupRequired,
        selectMfa = selectMfa,
        smsMfa = smsMfa,
        unknownChallenge = unknownChallenge,
      )
  }

  private class User(
    val username: String,
    var password: String,
    val email: String,
    var permanent: Boolean,
    var totpEnabled: Boolean = false,
    var setupRequired: Boolean = false,
    var selectMfa: Boolean = false,
    var smsMfa: Boolean = false,
    var unknownChallenge: Boolean = false,
    var totpCode: String = "123456",
    var resetCode: String? = null,
    var emailVerified: Boolean = true,
  )
}
