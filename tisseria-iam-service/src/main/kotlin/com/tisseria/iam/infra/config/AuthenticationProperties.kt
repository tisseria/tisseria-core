package com.tisseria.iam.infra.config

import com.tisseria.iam.domain.model.ChallengeType
import java.time.Duration
import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.validation.annotation.Validated

@Validated
@ConfigurationProperties("tisseria.iam.authentication")
data class AuthenticationProperties(
  val session: Session = Session(),
  val policy: Policy = Policy(),
) {
  data class Session(
    val backend: String = "memory",
    val ttl: Duration = Duration.ofMinutes(3),
    val maxAttempts: Int = 5,
    val redisUri: String = "redis://localhost:6379",
  )

  data class Policy(
    val forcePasswordChangeOnCreation: Boolean = false,
    val forcePasswordChangeOnCompromise: Boolean = true,
    val enabledChallenges: Set<ChallengeType> =
      setOf(
        ChallengeType.PASSWORD_CHANGE_REQUIRED,
        ChallengeType.TOTP_MFA_REQUIRED,
        ChallengeType.MFA_SETUP_REQUIRED,
        ChallengeType.MFA_SELECTION_REQUIRED,
      ),
  )
}
