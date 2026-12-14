package com.tisseria.iam.suite

import com.tisseria.iam.application.workflow.CollaboratorService
import com.tisseria.iam.domain.api.CreateCollaboratorCommand
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.HumanLoginClientConfig
import com.tisseria.iam.domain.model.PublicRecordCode
import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.domain.model.MembershipOrigin
import com.tisseria.iam.domain.model.MembershipState
import com.tisseria.iam.domain.model.ProductIdentityMapping
import com.tisseria.iam.domain.model.UserTokenClaims
import com.tisseria.iam.domain.spi.CollaboratorInvitation
import com.tisseria.iam.domain.spi.CollaboratorInvitationPort
import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi
import com.tisseria.iam.domain.spi.HumanLoginClientRegistrySpi
import com.tisseria.iam.domain.spi.MachineClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MembershipRepositorySpi
import com.tisseria.iam.infra.secondary.inmemory.DirectMembershipUnitOfWork
import com.tisseria.iam.infra.secondary.inmemory.InMemoryMembershipStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryProductIdentityMappingStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryRolePermissionStore
import com.tisseria.iam.infra.secondary.inmemory.ScriptedIdentityProvider
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import java.time.Clock
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class CollaboratorTest {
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
  private val logins =
    object : HumanLoginClientRegistrySpi {
      override fun loginClientForProduct(productCode: String) = HumanLoginClientConfig("pool", "tisseria", "secret")
    }
  private val identities = ScriptedIdentityProvider()
  private val mappings = InMemoryProductIdentityMappingStore()
  private val memberships = InMemoryMembershipStore()
  private val roles = InMemoryRolePermissionStore()
  private var nextId = 0
  private val invitations =
    object : CollaboratorInvitationPort {
      override fun available(): Boolean = false
      override fun send(invitation: CollaboratorInvitation): Boolean = false
    }

  private val grants =
    object : com.tisseria.iam.domain.api.ProductGrantApi {
      override fun get(caller: com.tisseria.iam.domain.model.UserTokenClaims, key: com.tisseria.iam.domain.api.ProductGrantKey) =
        com.tisseria.iam.domain.api.ProductGrant()

      override fun replace(
        caller: com.tisseria.iam.domain.model.UserTokenClaims,
        key: com.tisseria.iam.domain.api.ProductGrantKey,
        grant: com.tisseria.iam.domain.api.ProductGrant,
      ) = grant

      override fun allows(caller: com.tisseria.iam.domain.model.UserTokenClaims, targetProductId: String, tenantId: String?) = false

      override fun assertAdministrationScope(caller: com.tisseria.iam.domain.model.UserTokenClaims, key: com.tisseria.iam.domain.api.ProductGrantKey) {}
    }

  private val service = newService(memberships)

  private fun newService(store: MembershipRepositorySpi) =
    CollaboratorService(
      humans,
      machines,
      logins,
      identities,
      mappings,
      store,
      roles,
      { PublicRecordCode.fromIndex('M', ++nextId) },
      invitations,
      grants,
      DirectMembershipUnitOfWork(),
      Clock.systemUTC(),
    )

  @Test
  fun `creates collaborator with profile and one-time temporary password`() {
    bootstrapPrincipal()
    val created =
      service.create(
        claims("sub-admin"),
        "local",
        CreateCollaboratorCommand("andre", "André", "Dupont", "andre@example.com", null, setOf("MEMBER"), false),
      )
    assertTrue(created.identityCreated)
    assertFalse(created.invitationSent)
    assertNotNull(created.temporaryPassword)
    assertEquals("andre@example.com", created.loginUsername)
    assertEquals("andre", created.membership.username)
    assertEquals(MembershipState.INVITED, created.membership.state)
    assertEquals("andre@example.com", created.membership.email)
    assertTrue(PublicRecordCode.isMembership(created.membership.membershipId))
  }

  @Test
  fun `refuses a username or email already used on the tenant`() {
    bootstrapPrincipal()
    memberships.save(
      Membership(
        membershipId = "taken",
        productId = "tisseria",
        tenantId = "local",
        externalId = "sub-taken",
        roles = setOf("MEMBER"),
        state = MembershipState.ACTIVE,
        origin = MembershipOrigin.GRANTED,
        securityIdentifiers = setOf("sub-taken"),
        username = "andre",
        email = "andre@example.com",
      ),
    )
    val username =
      assertThrows<IamException> {
        service.create(
          claims("sub-admin"),
          "local",
          CreateCollaboratorCommand("andre", "A", "B", "other@example.com", null, setOf("MEMBER"), false),
        )
      }
    assertEquals(IamErrorCode.MEMBERSHIP_CONFLICT, username.code)
    assertFalse(identities.hasUser("other@example.com"))
    val email =
      assertThrows<IamException> {
        service.create(
          claims("sub-admin"),
          "local",
          CreateCollaboratorCommand("other", "A", "B", "andre@example.com", null, setOf("MEMBER"), false),
        )
      }
    assertEquals(IamErrorCode.MEMBERSHIP_CONFLICT, email.code)
    assertFalse(identities.hasUser("andre@example.com"))
  }

  @Test
  fun `removes the identity when membership persistence fails`() {
    bootstrapPrincipal()
    val failing =
      object : MembershipRepositorySpi by memberships {
        override fun save(membership: Membership) {
          if (membership.externalId != "sub-admin") {
            throw IamException(IamErrorCode.MEMBERSHIP_CONFLICT, "Membership already exists for this identity on the tenant")
          }
          memberships.save(membership)
        }
      }
    val error =
      assertThrows<IamException> {
        newService(failing).create(
          claims("sub-admin"),
          "local",
          CreateCollaboratorCommand("merlin", "Merlin", "M", "merlin@example.com", null, setOf("MEMBER"), false),
        )
      }
    assertEquals(IamErrorCode.MEMBERSHIP_CONFLICT, error.code)
    assertFalse(identities.hasUser("merlin@example.com"))
    assertEquals(null, memberships.findByExternalId("tisseria", "local", "sub-merlin@example.com"))
  }

  @Test
  fun `refuses an email that is not a full address and a phone without a country code`() {
    bootstrapPrincipal()
    val email =
      assertThrows<IamException> {
        service.create(
          claims("sub-admin"),
          "local",
          CreateCollaboratorCommand("alice", "Alice", "Martin", "alice", null, setOf("MEMBER"), false),
        )
      }
    assertEquals(IamErrorCode.INVALID_REQUEST, email.code)
    val phone =
      assertThrows<IamException> {
        service.create(
          claims("sub-admin"),
          "local",
          CreateCollaboratorCommand("alice", "Alice", "Martin", "alice@example.com", "+4381111111", setOf("MEMBER"), false),
        )
      }
    assertEquals(IamErrorCode.INVALID_REQUEST, phone.code)
  }

  @Test
  fun `stores a north american phone as E164`() {
    bootstrapPrincipal()
    val created =
      service.create(
        claims("sub-admin"),
        "local",
        CreateCollaboratorCommand("alice", "Alice", "Martin", "Alice@Example.COM", "438 111 1111", setOf("MEMBER"), false),
      )
    assertEquals("alice@example.com", created.membership.email)
    assertEquals("+14381111111", created.membership.phoneNumber)
  }

  @Test
  fun `refuses invitation when notification is unavailable`() {
    bootstrapPrincipal()
    assertThrows<IamException> {
      service.create(
        claims("sub-admin"),
        "local",
        CreateCollaboratorCommand("a", "A", "B", "x@example.com", null, setOf("MEMBER"), true),
      )
    }.also { assertEquals(IamErrorCode.ACCESS_CONTEXT_UNAVAILABLE, it.code) }
  }

  private fun bootstrapPrincipal() {
    roles.put("tisseria", "OWNER", emptySet(), principal = true)
    roles.put("tisseria", "MEMBER", emptySet())
    memberships.save(
      Membership(
        membershipId = "admin",
        productId = "tisseria",
        tenantId = "local",
        externalId = "sub-admin",
        roles = setOf("OWNER"),
        state = MembershipState.ACTIVE,
        origin = MembershipOrigin.ACCOUNT_OPENING,
        securityIdentifiers = setOf("sub-admin"),
      ),
    )
    mappings.register(ProductIdentityMapping("tisseria", "sub-admin", "admin"))
  }

  private fun claims(subject: String): UserTokenClaims = UserTokenClaims(subject, null, null, null, "access", "tisseria")
}