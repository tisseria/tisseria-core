package com.tisseria.iam.infra.converter

import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.domain.spi.HumanLoginClientRegistrySpi
import com.tisseria.iam.domain.spi.IdentityProviderPort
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
}