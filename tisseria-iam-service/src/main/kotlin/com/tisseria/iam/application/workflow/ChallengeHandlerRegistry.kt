package com.tisseria.iam.application.workflow

import com.tisseria.iam.domain.model.ChallengeType

class ChallengeHandlerRegistry(
  handlers: List<ChallengeHandler>,
) {
  private val registry = handlers.associateBy { it.type }

  init {
    require(registry.size == handlers.size) { "Challenge handlers must have distinct types" }
  }

  fun resolve(type: ChallengeType): ChallengeHandler? = registry[type]
}
