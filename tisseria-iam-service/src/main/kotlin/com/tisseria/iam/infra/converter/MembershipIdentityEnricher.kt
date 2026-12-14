package com.tisseria.iam.infra.converter

import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.domain.spi.HumanLoginClientRegistrySpi
import com.tisseria.iam.domain.spi.IdentityProviderPort
import com.tisseria.iam.domain.spi.model.HumanAuthAttributes
import org.springframework.stereotype.Component

@Component
class MembershipIdentityEnricher(
  private val loginClients: HumanLoginClientRegistrySpi,
  private val identities: IdentityProviderPort,
) {
  fun emailVerified(membership: Membership): Boolean? {
    val login = membership.email?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
    val client = loginClients.loginClientForProduct(membership.productId) ?: return null
    return identities.humanAuthAttributes(client, login)?.emailVerified
  }

  /** Lecture d'affichage. Le document membership n'est pas modifié. */
  fun contact(membership: Membership): HumanAuthAttributes? {
    val client = loginClients.loginClientForProduct(membership.productId) ?: return null
    val subject = membership.externalId.trim()
    if (subject.isNotEmpty()) {
      identities.humanContactBySubject(client, subject)?.let { return it }
    }
    return emailVerified(membership)?.let { HumanAuthAttributes(emailVerified = it, email = membership.email) }
  }
}