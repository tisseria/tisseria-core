package com.tisseria.iam.suite

import com.tisseria.iam.application.workflow.MembershipService
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.domain.model.MembershipOrigin
import com.tisseria.iam.domain.model.MembershipState
import com.tisseria.iam.domain.model.ProductIdentityMapping
import com.tisseria.iam.domain.model.UserTokenClaims
import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi
import com.tisseria.iam.domain.spi.InvalidationIdGeneratorSpi
import com.tisseria.iam.domain.spi.MachineClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MembershipIdGeneratorSpi
import com.tisseria.iam.infra.secondary.inmemory.DirectMembershipUnitOfWork
import com.tisseria.iam.infra.secondary.inmemory.InMemoryAccessInvalidationOutbox
import com.tisseria.iam.infra.secondary.inmemory.InMemoryMembershipStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryPersonStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryProductIdentityMappingStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryRolePermissionStore
import java.time.Clock
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class PersonProfileTest {
  private val humans =
    object : HumanClientProductRegistrySpi {
      override fun productCodeForHumanClient(clientId: String) = if (clientId == "tisseria") "tisseria" else null
      override fun humanClientIdForProduct(productCode: String) = "tisseria"
      override fun registeredHumanClientIds() = setOf("tisseria")
    }
  private val machines =
    object : MachineClientProductRegistrySpi {
      override fun productCodeForMachineClient(clientId: String) = null
      override fun machineClientIdForProduct(productCode: String) = null
      override fun registeredMachineClientIds() = emptySet<String>()
    }
  private val memberships = InMemoryMembershipStore()
  private val persons = InMemoryPersonStore()
  private val roles = InMemoryRolePermissionStore()
  private val identities = InMemoryProductIdentityMappingStore()
  private val service =
    MembershipService(
      humanClients = humans,
      machineClients = machines,
      identities = identities,
      memberships = memberships,
      roles = roles,
      ids = MembershipIdGeneratorSpi { "M000-0000-001" },
      unitOfWork = DirectMembershipUnitOfWork(),
      invalidations = InMemoryAccessInvalidationOutbox(),
      invalidationIds = InvalidationIdGeneratorSpi { "inv-1" },
      clock = Clock.systemUTC(),
      persons = persons,
    )

  @Test
  fun `a profile change is stored once and copied onto every seat`() {
    bootstrap()
    val updated =
      service.updateProfile(
        claims("sub-admin"),
        "local",
        "seat-tisseria",
        "André",
        "Dupont",
        "438 111 1111",
      )
    assertEquals("André", updated.firstName)
    assertEquals("+14381111111", updated.phoneNumber)
    assertEquals(false, updated.phoneVerified)
    val escalia = memberships.findByMembershipId("escalia", "local", "seat-escalia")
    assertEquals("André", escalia?.firstName)
    assertEquals("Dupont", escalia?.lastName)
    assertEquals("+14381111111", escalia?.phoneNumber)
    assertEquals(false, escalia?.phoneVerified)
    assertEquals("+14381111111", persons.findByExternalId("sub-andre")?.phoneNumber)

    val seats = service.listSeats(claims("sub-admin"), "local", "seat-tisseria")
    assertEquals(setOf("tisseria", "escalia"), seats.seats.map { it.productId }.toSet())
  }

  @Test
  fun `keeps phone verification when the number does not change and rejects a national number with a plus`() {
    bootstrap()
    service.updateProfile(claims("sub-admin"), "local", "seat-tisseria", "André", "Dupont", "438 111 1111")
    persons.save(persons.findByExternalId("sub-andre")!!.copy(phoneVerified = true))
    val kept =
      service.updateProfile(claims("sub-admin"), "local", "seat-tisseria", "André", "Dupont", "+1 438 111 1111")
    assertEquals(true, kept.phoneVerified)
    val error =
      assertThrows<IamException> {
        service.updateProfile(claims("sub-admin"), "local", "seat-tisseria", "André", "Dupont", "+4381111111")
      }
    assertEquals(IamErrorCode.INVALID_REQUEST, error.code)
  }

  private fun bootstrap() {
    roles.put("tisseria", "OWNER", emptySet(), principal = true)
    identities.register(ProductIdentityMapping("tisseria", "sub-admin", "seat-admin"))
    memberships.save(seat("seat-admin", "tisseria", "sub-admin", "admin"))
    memberships.save(seat("seat-tisseria", "tisseria", "sub-andre", "André"))
    memberships.save(seat("seat-escalia", "escalia", "sub-andre", "Old"))
  }

  private fun seat(id: String, product: String, externalId: String, firstName: String) =
    Membership(
      membershipId = id,
      productId = product,
      tenantId = "local",
      externalId = externalId,
      roles = setOf("OWNER"),
      state = MembershipState.ACTIVE,
      origin = MembershipOrigin.GRANTED,
      securityIdentifiers = setOf(externalId),
      firstName = firstName,
      lastName = "Dupont",
      phoneNumber = "+4381111111",
    )

  private fun claims(subject: String) = UserTokenClaims(subject, null, null, null, "access", "tisseria")
}
