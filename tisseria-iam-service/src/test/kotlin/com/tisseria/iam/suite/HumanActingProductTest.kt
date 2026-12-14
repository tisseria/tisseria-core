package com.tisseria.iam.suite

import com.tisseria.iam.application.workflow.HumanActingProduct
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.domain.model.MembershipOrigin
import com.tisseria.iam.domain.model.MembershipState
import com.tisseria.iam.domain.model.UserTokenClaims
import com.tisseria.iam.domain.spi.ActingProductRequestSpi
import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MachineClientProductRegistrySpi
import com.tisseria.iam.infra.secondary.inmemory.InMemoryMembershipStore
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.time.Instant

class HumanActingProductTest {
  private val humans =
    object : HumanClientProductRegistrySpi {
      override fun productCodeForHumanClient(clientId: String) = if (clientId == "tisseria-client") "tisseria" else null
      override fun humanClientIdForProduct(productCode: String) =
        when (productCode) {
          "tisseria" -> "tisseria-client"
          "escalia" -> "escalia-client"
          else -> null
        }
      override fun registeredHumanClientIds() = setOf("tisseria-client", "escalia-client")
    }
  private val machines =
    object : MachineClientProductRegistrySpi {
      override fun productCodeForMachineClient(clientId: String) = null
      override fun machineClientIdForProduct(productCode: String) = null
      override fun registeredMachineClientIds() = emptySet<String>()
    }
  private val memberships = InMemoryMembershipStore()
  private var requested: String? = null
  private val acting =
    HumanActingProduct(humans, machines, memberships, ActingProductRequestSpi { requested })

  @Test
  fun `the token product is kept when the caller does not ask for another`() {
    seat("tisseria", "sub-andre")
    assertEquals("tisseria", acting.resolve(claims()))
  }

  @Test
  fun `an active seat opens the requested product with the same token`() {
    seat("tisseria", "sub-andre")
    seat("escalia", "sub-andre", membershipId = "seat-escalia")
    requested = "escalia"
    assertEquals("escalia", acting.resolve(claims()))
  }

  @Test
  fun `an internal token minted for another product opens that product without a header`() {
    seat("tisseria", "sub-andre")
    seat("escalia", "sub-andre", membershipId = "seat-escalia")
    assertEquals("escalia", acting.resolve(claims().copy(productId = "escalia")))
  }

  @Test
  fun `a product without an active seat is refused`() {
    seat("tisseria", "sub-andre")
    requested = "escalia"
    val error = assertThrows<IamException> { acting.resolve(claims()) }
    assertEquals(IamErrorCode.ACCESS_DENIED, error.code)
  }

  private fun claims() = UserTokenClaims("sub-andre", null, null, null, "access", "tisseria-client")

  private fun seat(productId: String, externalId: String, membershipId: String = "seat-$productId") {
    memberships.save(
      Membership(
        membershipId = membershipId,
        productId = productId,
        tenantId = "local",
        roles = setOf("OWNER"),
        state = MembershipState.ACTIVE,
        origin = MembershipOrigin.GRANTED,
        externalId = externalId,
        createdAt = Instant.parse("2026-01-01T00:00:00Z"),
      ),
    )
  }
}
