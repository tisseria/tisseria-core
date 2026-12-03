package com.tisseria.iam.tester

import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.model.ChallengeResponse
import com.tisseria.iam.testutil.fluent.HumanPasswordLoginTesterResult
import java.time.Duration
import java.time.Instant

interface HumanPasswordLoginTester {
  fun clear()

  fun login(username: String, password: String, productCode: String): HumanPasswordLoginTesterResult

  fun respond(
    challengeId: String,
    productCode: String,
    response: ChallengeResponse,
  ): HumanPasswordLoginTesterResult

  fun assertUnknownProduct(productCode: String)

  fun assertLoginRejected(username: String, password: String, productCode: String, code: IamErrorCode)

  fun assertRespondRejected(
    challengeId: String,
    productCode: String,
    response: ChallengeResponse,
    code: IamErrorCode,
  )

  fun provision(username: String, password: String, productCode: String, email: String)

  fun assertProvisioningRollsBack()

  fun requestReset(username: String, productCode: String)

  fun confirmReset(username: String, productCode: String, code: String, newPassword: String)

  fun assertConfirmRejected(username: String, productCode: String, code: String, newPassword: String, codeExpected: IamErrorCode)

  fun beginTotp(accessToken: String): String

  fun confirmTotp(accessToken: String, code: String)

  fun markCompromised(username: String)

  fun markCompromisedLinkedSubject(subject: String, loginEmail: String)

  fun assertAccessRevoked(username: String, subject: String, issuedAt: Instant)

  fun assertAccessAllowed(username: String, subject: String, issuedAt: Instant)

  fun advance(duration: Duration)

  fun assertConcurrentClaimAndReplay()

  fun assertProviderErrorsDoNotLeak()

  fun failNextLogin(code: IamErrorCode)
}
