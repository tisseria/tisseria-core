package com.tisseria.iam.domain.spi

import com.tisseria.iam.domain.model.ChallengeSession
import java.time.Instant

interface ChallengeSessionPort {
  fun save(session: ChallengeSession, now: Instant): ChallengeSession

  fun claim(id: String, binding: String, now: Instant): ChallengeSession?

  fun release(session: ChallengeSession)

  fun replace(previousId: String, session: ChallengeSession, now: Instant): ChallengeSession

  fun complete(id: String)
}
