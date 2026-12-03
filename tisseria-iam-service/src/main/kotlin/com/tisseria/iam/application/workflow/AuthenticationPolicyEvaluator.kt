package com.tisseria.iam.application.workflow

import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.model.AuthenticationPolicy
import com.tisseria.iam.domain.model.AuthenticationStep
import org.slf4j.LoggerFactory

class AuthenticationPolicyEvaluator(
  private val policy: AuthenticationPolicy,
) {
  fun evaluate(step: AuthenticationStep): AuthenticationStep =
    if (step is AuthenticationStep.Challenge && step.type !in policy.enabledChallenges) {
      log.warn("auth.policy.challenge_disabled type={}", step.type)
      AuthenticationStep.Failed(IamErrorCode.CHALLENGE_NOT_ENABLED)
    } else {
      step
    }

  companion object {
    private val log = LoggerFactory.getLogger(AuthenticationPolicyEvaluator::class.java)
  }
}
