package com.tisseria.iam.application.workflow

import com.tisseria.iam.domain.exception.AuthenticationFailures
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.AuthenticationPolicy
import com.tisseria.iam.domain.model.AuthenticationStep
import com.tisseria.iam.domain.model.ChallengeResponse
import com.tisseria.iam.domain.model.ChallengeSession
import com.tisseria.iam.domain.model.HumanLoginClientConfig
import com.tisseria.iam.domain.spi.ChallengeSessionPort
import java.time.Clock
import org.slf4j.LoggerFactory

class AuthenticationChallengeManager(
  private val sessions: ChallengeSessionPort,
  private val registry: ChallengeHandlerRegistry,
  private val evaluator: AuthenticationPolicyEvaluator,
  private val policy: AuthenticationPolicy,
  private val clock: Clock,
  private val maxAttempts: Int,
) {
  fun respond(
    challengeId: String,
    productCode: String,
    response: ChallengeResponse,
    client: HumanLoginClientConfig,
  ): AuthenticationStep {
    val session =
      sessions.claim(challengeId, productCode, clock.instant())
        ?: run {
          log.warn("auth.challenge.unavailable challengeId={} product={}", challengeId, productCode)
          return AuthenticationStep.Failed(IamErrorCode.CHALLENGE_INVALID_OR_EXPIRED)
        }
    if (session.type !in policy.enabledChallenges) {
      log.warn("auth.challenge.disabled challengeId={} type={}", session.id, session.type)
      sessions.complete(session.id)
      return AuthenticationStep.Failed(IamErrorCode.CHALLENGE_NOT_ENABLED)
    }
    val handler = registry.resolve(session.type)
    if (handler == null) {
      log.warn("auth.challenge.unsupported challengeId={} type={}", session.id, session.type)
      sessions.complete(session.id)
      return AuthenticationStep.Failed(IamErrorCode.UNSUPPORTED_CHALLENGE)
    }
    return try {
      when (val step = evaluator.evaluate(handler.handle(session, response, client))) {
        is AuthenticationStep.Failed -> AuthenticationStep.Failed(settleFailure(session, step.code))
        is AuthenticationStep.Authenticated -> {
          sessions.complete(session.id)
          step
        }
        is AuthenticationStep.Challenge -> step.copy(replacesId = session.id, productCode = session.productCode)
      }
    } catch (ex: IamException) {
      throw AuthenticationFailures.exception(settleFailure(session, ex.code))
    } catch (ex: RuntimeException) {
      log.error("auth.challenge.aborted challengeId={} type={}", session.id, session.type, ex)
      sessions.release(session)
      throw ex
    }
  }

  private fun settleFailure(session: ChallengeSession, code: IamErrorCode): IamErrorCode {
    val retryable = code == IamErrorCode.INVALID_CODE || code == IamErrorCode.INVALID_CHALLENGE_RESPONSE
    val nextAttempts = session.attempts + 1
    if (retryable && nextAttempts < maxAttempts) {
      log.warn(
        "auth.challenge.retry challengeId={} type={} code={} attempt={} max={}",
        session.id,
        session.type,
        code,
        nextAttempts,
        maxAttempts,
      )
      sessions.release(session.copy(attempts = nextAttempts))
      return code
    }
    sessions.complete(session.id)
    if (retryable) {
      log.warn(
        "auth.challenge.exhausted challengeId={} type={} attempt={} max={}",
        session.id,
        session.type,
        nextAttempts,
        maxAttempts,
      )
      return IamErrorCode.TOO_MANY_REQUESTS
    }
    return code
  }

  companion object {
    private val log = LoggerFactory.getLogger(AuthenticationChallengeManager::class.java)
  }
}
