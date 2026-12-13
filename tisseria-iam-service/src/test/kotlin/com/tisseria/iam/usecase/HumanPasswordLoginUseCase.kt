package com.tisseria.iam.usecase

import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.model.ChallengeResponse
import com.tisseria.iam.domain.model.ChallengeType
import com.tisseria.iam.tester.HumanPasswordLoginTester
import java.time.Duration
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

abstract class HumanPasswordLoginUseCase {
  protected abstract val tester: HumanPasswordLoginTester

  @BeforeEach
  fun reset() = tester.clear()

  @Test
  fun `AUTH-05 POST auth login resolves Cognito tokens for registered product`() {
    tester.login("alice@tisseria.example", "secret", "tisseria")
      .assertAccessToken("access:alice@tisseria.example")
      .assertNoCognitoSessionExposed()
  }

  @Test
  fun `AUTH-06 unknown product is rejected with UNKNOWN_PRODUCT`() {
    tester.assertUnknownProduct("unknown")
  }

  @Test
  fun `AUTH-07 invalid credentials are rejected without account details`() {
    tester.assertLoginRejected("alice@tisseria.example", "bad", "tisseria", IamErrorCode.INVALID_CREDENTIALS)
    tester.assertLoginRejected("missing@tisseria.example", "secret", "tisseria", IamErrorCode.INVALID_CREDENTIALS)
  }

  @Test
  fun `AUTH-08 definitive provisioning asks for the email code before tokens`() {
    tester.provision("created@tisseria.example", "chosen-secret", "tisseria", "created@tisseria.example")
    val challenge =
      tester.login("created@tisseria.example", "chosen-secret", "tisseria")
        .assertChallenge(ChallengeType.EMAIL_OTP_REQUIRED)
        .assertNoCognitoSessionExposed()
    tester.respond(
      challenge.challengeId(),
      "tisseria",
      ChallengeResponse.VerificationCode("123456"),
    ).assertAccessToken("access:created@tisseria.example")
  }

  @Test
  fun `AUTH-09 partial provisioning failure leaves no usable account`() {
    tester.assertProvisioningRollsBack()
  }

  @Test
  fun `AUTH-10 temporary password requires a change before tokens are issued`() {
    val challenge = tester.login("temp@tisseria.example", "secret", "tisseria")
      .assertChallenge(ChallengeType.PASSWORD_CHANGE_REQUIRED)
      .assertNoCognitoSessionExposed()
    tester.respond(
      challenge.challengeId(),
      "tisseria",
      ChallengeResponse.PasswordChange("chosen-secret"),
    ).assertAccessToken("access:temp@tisseria.example")
  }

  @Test
  fun `AUTH-11 password recovery does not enumerate accounts`() {
    tester.requestReset("missing@tisseria.example", "tisseria")
    tester.requestReset("reset@tisseria.example", "tisseria")
    tester.assertConfirmRejected(
      "reset@tisseria.example",
      "tisseria",
      "000000",
      "other-secret",
      IamErrorCode.INVALID_CODE,
    )
    tester.confirmReset("reset@tisseria.example", "tisseria", "654321", "other-secret")
    tester.login("reset@tisseria.example", "other-secret", "tisseria")
      .assertAccessToken("access:reset@tisseria.example")
  }

  @Test
  fun `AUTH-12 wrong TOTP code can be retried then accepted`() {
    val challenge = tester.login("retry@tisseria.example", "secret", "tisseria")
      .assertChallenge(ChallengeType.TOTP_MFA_REQUIRED)
    tester.assertRespondRejected(
      challenge.challengeId(),
      "tisseria",
      ChallengeResponse.VerificationCode("000000"),
      IamErrorCode.INVALID_CODE,
    )
    tester.respond(
      challenge.challengeId(),
      "tisseria",
      ChallengeResponse.VerificationCode("123456"),
    ).assertAccessToken("access:retry@tisseria.example")
  }

  @Test
  fun `AUTH-13 too many invalid codes close the challenge`() {
    val challenge = tester.login("totp@tisseria.example", "secret", "tisseria").assertChallenge(ChallengeType.TOTP_MFA_REQUIRED)
    repeat(4) {
      tester.assertRespondRejected(
        challenge.challengeId(),
        "tisseria",
        ChallengeResponse.VerificationCode("000000"),
        IamErrorCode.INVALID_CODE,
      )
    }
    tester.assertRespondRejected(
      challenge.challengeId(),
      "tisseria",
      ChallengeResponse.VerificationCode("000000"),
      IamErrorCode.TOO_MANY_REQUESTS,
    )
    tester.assertRespondRejected(
      challenge.challengeId(),
      "tisseria",
      ChallengeResponse.VerificationCode("123456"),
      IamErrorCode.CHALLENGE_INVALID_OR_EXPIRED,
    )
  }

  @Test
  fun `AUTH-14 expired challenge cannot be answered`() {
    val challenge = tester.login("totp@tisseria.example", "secret", "tisseria").assertChallenge(ChallengeType.TOTP_MFA_REQUIRED)
    tester.advance(Duration.ofMinutes(4))
    tester.assertRespondRejected(
      challenge.challengeId(),
      "tisseria",
      ChallengeResponse.VerificationCode("123456"),
      IamErrorCode.CHALLENGE_INVALID_OR_EXPIRED,
    )
  }

  @Test
  fun `AUTH-15 successive challenges replace the previous session`() {
    val password = tester.login("cascade@tisseria.example", "secret", "tisseria")
      .assertChallenge(ChallengeType.PASSWORD_CHANGE_REQUIRED)
    val totp = tester.respond(
      password.challengeId(),
      "tisseria",
      ChallengeResponse.PasswordChange("chosen-secret"),
    ).assertChallenge(ChallengeType.TOTP_MFA_REQUIRED)
    tester.assertRespondRejected(
      password.challengeId(),
      "tisseria",
      ChallengeResponse.PasswordChange("again"),
      IamErrorCode.CHALLENGE_INVALID_OR_EXPIRED,
    )
    tester.respond(totp.challengeId(), "tisseria", ChallengeResponse.VerificationCode("123456"))
      .assertAccessToken("access:cascade@tisseria.example")
    tester.assertRespondRejected(
      totp.challengeId(),
      "tisseria",
      ChallengeResponse.VerificationCode("123456"),
      IamErrorCode.CHALLENGE_INVALID_OR_EXPIRED,
    )
  }

  @Test
  fun `AUTH-16 unknown challenge blocks the login`() {
    tester.assertLoginRejected("unknown@tisseria.example", "secret", "tisseria", IamErrorCode.UNSUPPORTED_CHALLENGE)
  }

  @Test
  fun `AUTH-17 disabled SMS challenge blocks the login`() {
    tester.assertLoginRejected("sms@tisseria.example", "secret", "tisseria", IamErrorCode.CHALLENGE_NOT_ENABLED)
  }

  @Test
  fun `AUTH-18 concurrent claim has a single winner and completed sessions cannot be replayed`() {
    tester.assertConcurrentClaimAndReplay()
  }

  @Test
  fun `AUTH-19b compromise linked by subject still forces password change for email login`() {
    tester.markCompromisedLinkedSubject("compromised-sub-only", "compromised@tisseria.example")
    tester.login("compromised@tisseria.example", "secret", "tisseria")
      .assertChallenge(ChallengeType.PASSWORD_CHANGE_REQUIRED, "SECURITY_COMPROMISE")
  }

  @Test
  fun `AUTH-19 compromise blocks previous JWT and forces a password change`() {
    tester.markCompromised("compromised@tisseria.example")
    tester.assertAccessRevoked("compromised@tisseria.example", "compromised-sub", java.time.Instant.parse("2020-01-01T00:00:00Z"))
    val challenge = tester.login("compromised@tisseria.example", "secret", "tisseria")
      .assertChallenge(ChallengeType.PASSWORD_CHANGE_REQUIRED, "SECURITY_COMPROMISE")
      .assertNoCognitoSessionExposed()
    tester.advance(Duration.ofMinutes(1))
    tester.respond(
      challenge.challengeId(),
      "tisseria",
      ChallengeResponse.PasswordChange("rotated-secret"),
    ).assertAccessToken("access:compromised@tisseria.example")
    tester.assertAccessAllowed(
      "compromised@tisseria.example",
      "compromised-sub",
      java.time.Instant.parse("2026-06-01T12:02:00Z"),
    )
  }

  @Test
  fun `AUTH-20 MFA setup returns a secret then accepts the verification code`() {
    val challenge = tester.login("setup@tisseria.example", "secret", "tisseria")
      .assertChallenge(ChallengeType.MFA_SETUP_REQUIRED)
      .assertSecretCode("TOTPSECRET")
      .assertNoCognitoSessionExposed()
    tester.respond(
      challenge.challengeId(),
      "tisseria",
      ChallengeResponse.VerificationCode("123456"),
    ).assertAccessToken("access:setup@tisseria.example")
  }

  @Test
  fun `AUTH-21 MFA selection rejects disabled SMS and continues with TOTP`() {
    val selection = tester.login("select@tisseria.example", "secret", "tisseria")
      .assertChallenge(ChallengeType.MFA_SELECTION_REQUIRED)
    tester.assertRespondRejected(
      selection.challengeId(),
      "tisseria",
      ChallengeResponse.MfaSelection("SMS_MFA"),
      IamErrorCode.CHALLENGE_NOT_ENABLED,
    )
    val again = tester.login("select@tisseria.example", "secret", "tisseria")
      .assertChallenge(ChallengeType.MFA_SELECTION_REQUIRED)
    val totp = tester.respond(
      again.challengeId(),
      "tisseria",
      ChallengeResponse.MfaSelection("SOFTWARE_TOKEN_MFA"),
    ).assertChallenge(ChallengeType.TOTP_MFA_REQUIRED)
    tester.respond(totp.challengeId(), "tisseria", ChallengeResponse.VerificationCode("123456"))
      .assertAccessToken("access:select@tisseria.example")
  }

  @Test
  fun `AUTH-22 voluntary TOTP enrollment is required on the next login`() {
    tester.login("enroll@tisseria.example", "secret", "tisseria").assertAccessToken("access:enroll@tisseria.example")
    val secret = tester.beginTotp("access:enroll@tisseria.example")
    org.junit.jupiter.api.Assertions.assertEquals("TOTPSECRET", secret)
    tester.confirmTotp("access:enroll@tisseria.example", "123456")
    tester.login("enroll@tisseria.example", "secret", "tisseria").assertChallenge(ChallengeType.TOTP_MFA_REQUIRED)
  }

  @Test
  fun `AUTH-23 provider throttling and outage are normalized`() {
    tester.failNextLogin(IamErrorCode.TOO_MANY_REQUESTS)
    tester.assertLoginRejected("alice@tisseria.example", "secret", "tisseria", IamErrorCode.TOO_MANY_REQUESTS)
    tester.failNextLogin(IamErrorCode.IDENTITY_PROVIDER_ERROR)
    tester.assertLoginRejected("alice@tisseria.example", "secret", "tisseria", IamErrorCode.IDENTITY_PROVIDER_ERROR)
  }

  @Test
  fun `AUTH-24 Cognito errors do not expose provider messages`() {
    tester.assertProviderErrorsDoNotLeak()
  }
}
