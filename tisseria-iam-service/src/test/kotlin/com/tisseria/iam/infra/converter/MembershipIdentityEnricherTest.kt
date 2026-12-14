package com.tisseria.iam.infra.converter

import com.tisseria.iam.domain.model.HumanLoginClientConfig
import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.domain.model.MembershipOrigin
import com.tisseria.iam.domain.model.MembershipState
import com.tisseria.iam.domain.spi.HumanLoginClientRegistrySpi
import com.tisseria.iam.infra.secondary.inmemory.ScriptedIdentityProvider
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class MembershipIdentityEnricherTest {
  @Test
  fun `contact reads the sign-in email from Cognito by subject`() {
    val identities = ScriptedIdentityProvider()
    val client = HumanLoginClientConfig("pool", "tisseria", "secret")
    val subject = identities.openHumanIdentity(client, "andre@exemple.com", "Abcd!23456", "andre@exemple.com")
    val enricher =
      MembershipIdentityEnricher(
        object : HumanLoginClientRegistrySpi {
          override fun loginClientForProduct(productCode: String) = client
        },
        identities,
      )

    val contact =
      enricher.contact(
        Membership(
          membershipId = "M023-PRZ8-1MW",
          productId = "tisseria",
          tenantId = "local",
          roles = setOf("OWNER"),
          state = MembershipState.ACTIVE,
          origin = MembershipOrigin.GRANTED,
          externalId = subject,
          username = "andre",
        ),
      )

    assertEquals("andre@exemple.com", contact?.email)
    assertEquals(false, contact?.emailVerified)
  }
}
