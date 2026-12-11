package com.tisseria.iam.application.workflow

import com.tisseria.iam.domain.model.MembershipState
import com.tisseria.iam.domain.spi.HumanLoginClientRegistrySpi
import com.tisseria.iam.domain.spi.IdentityProviderPort
import com.tisseria.iam.domain.spi.MembershipRepositorySpi
import java.time.Clock
import org.slf4j.LoggerFactory

class MembershipActivationService(
  private val memberships: MembershipRepositorySpi,
  private val identities: IdentityProviderPort,
  private val loginClients: HumanLoginClientRegistrySpi,
  private val clock: Clock,
) {
  fun onChallengeRequired(productCode: String, loginUsername: String) {
    val productId = productCode.trim().lowercase()
    val subject = resolveSubject(productId, loginUsername) ?: return
    promote(productId, subject, setOf(MembershipState.INVITED, MembershipState.PENDING), MembershipState.ACTIVATION_PENDING)
  }

  fun onAuthenticated(productCode: String, subject: String) {
    val productId = productCode.trim().lowercase()
    val normalizedSubject = subject.trim()
    if (normalizedSubject.isEmpty()) return
    promote(
      productId,
      normalizedSubject,
      setOf(MembershipState.INVITED, MembershipState.ACTIVATION_PENDING, MembershipState.PENDING),
      MembershipState.ACTIVE,
    )
  }

  private fun resolveSubject(productId: String, loginUsername: String): String? {
    val client = loginClients.loginClientForProduct(productId) ?: return null
    return identities.resolveHumanSubject(client, loginUsername.trim())
  }

  private fun promote(productId: String, subject: String, from: Set<MembershipState>, to: MembershipState) {
    val updated =
      memberships.listByProduct(productId).filter { membership ->
        membership.externalId == subject && membership.state in from
      }
    if (updated.isEmpty()) return
    updated.forEach { membership ->
      memberships.save(
        membership.copy(
          state = to,
          lastLoginAt = if (to == MembershipState.ACTIVE) clock.instant() else membership.lastLoginAt,
        ),
      )
      log.info(
        "iam.membership.activation product={} tenant={} membershipId={} from={} to={}",
        membership.productId,
        membership.tenantId,
        membership.membershipId,
        membership.state,
        to,
      )
    }
  }

  companion object {
    private val log = LoggerFactory.getLogger(MembershipActivationService::class.java)
  }
}