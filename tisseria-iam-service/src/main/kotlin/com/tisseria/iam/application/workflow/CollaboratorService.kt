package com.tisseria.iam.application.workflow

import com.tisseria.iam.domain.api.CollaboratorApi
import com.tisseria.iam.domain.api.CollaboratorProductAccess
import com.tisseria.iam.domain.api.CreateCollaboratorCommand
import com.tisseria.iam.domain.api.CreatedCollaborator
import com.tisseria.iam.domain.api.ProductGrant
import com.tisseria.iam.domain.api.ProductGrantApi
import com.tisseria.iam.domain.api.ProductGrantKey
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.ContactRules
import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.domain.model.MembershipOrigin
import com.tisseria.iam.domain.model.MembershipState
import com.tisseria.iam.domain.model.ProductIdentityMapping
import com.tisseria.iam.domain.model.UserTokenClaims
import com.tisseria.iam.domain.spi.CollaboratorInvitation
import com.tisseria.iam.domain.spi.CollaboratorInvitationPort
import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi
import com.tisseria.iam.domain.spi.HumanLoginClientRegistrySpi
import com.tisseria.iam.domain.spi.IdentityProviderPort
import com.tisseria.iam.domain.spi.MachineClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MembershipIdGeneratorSpi
import com.tisseria.iam.domain.spi.MembershipRepositorySpi
import com.tisseria.iam.domain.spi.MembershipUnitOfWorkSpi
import com.tisseria.iam.domain.spi.ProductIdentityMappingSpi
import com.tisseria.iam.domain.spi.ProductRoleCatalogSpi
import com.tisseria.iam.domain.validator.MembershipRules
import java.security.SecureRandom
import java.time.Clock
import org.slf4j.LoggerFactory

class CollaboratorService(
  private val humanClients: HumanClientProductRegistrySpi,
  private val machineClients: MachineClientProductRegistrySpi,
  private val loginClients: HumanLoginClientRegistrySpi,
  private val identities: IdentityProviderPort,
  private val identityMappings: ProductIdentityMappingSpi,
  private val memberships: MembershipRepositorySpi,
  private val roles: ProductRoleCatalogSpi,
  private val membershipIds: MembershipIdGeneratorSpi,
  private val invitations: CollaboratorInvitationPort,
  private val productGrants: ProductGrantApi,
  private val unitOfWork: MembershipUnitOfWorkSpi,
  private val clock: Clock,
  private val actingProduct: HumanActingProduct? = null,
) : CollaboratorApi {

  override fun create(caller: UserTokenClaims, tenantId: String, command: CreateCollaboratorCommand): CreatedCollaborator {
    val tenant = requireText(tenantId, "tenantId")
    val productId = resolveHumanProductId(caller)
    val actor = resolveCaller(caller, tenant)
    requirePrincipal(actor, tenant)
    if (command.sendInvitation && !invitations.available()) {
      throw IamException(IamErrorCode.ACCESS_CONTEXT_UNAVAILABLE, "Notification service is not available")
    }
    val profileUsername = requireText(command.username, "username")
    val firstName = requireText(command.firstName, "firstName")
    val lastName = requireText(command.lastName, "lastName")
    val email = ContactRules.email(command.email)
    val phone = ContactRules.phone(command.phoneNumber)
    val requestedRoles = requireRoles(command.roles)
    ensureKnownRoles(productId, requestedRoles)
    if (roles.principalRole(productId)?.trim()?.takeIf { it.isNotEmpty() } in requestedRoles) {
      throw IamException(IamErrorCode.ACCESS_DENIED, "Principal role cannot be assigned through collaborator creation")
    }
    val loginUsername = email
    val client =
      loginClients.loginClientForProduct(productId)
        ?: throw IamException(IamErrorCode.UNKNOWN_PRODUCT, "Unknown or unconfigured product")
    ensureUniqueProfile(productId, tenant, profileUsername, email)

    val existingSubject = identities.resolveHumanSubject(client, loginUsername)
    var identityCreated = false
    var temporaryPassword: String? = null

    try {
      val subject: String
      if (existingSubject != null) {
        subject = existingSubject
        val mapping = identityMappings.findByProductAndSubject(productId, subject)
        if (mapping != null && !mapping.active) {
          throw IamException(IamErrorCode.IDENTITY_NOT_FOUND, "Identity is not active for this product")
        }
      } else {
        temporaryPassword = generateTemporaryPassword()
        identities.provisionTemporaryUser(client, loginUsername, temporaryPassword, email)
        identityCreated = true
        subject =
          identities.resolveHumanSubject(client, loginUsername)
            ?: throw IamException(IamErrorCode.IDENTITY_PROVIDER_ERROR, "Identity subject could not be resolved")
      }

      return unitOfWork.write {
        val existingMembership = memberships.findByExternalId(productId, tenant, subject)
        if (existingMembership != null && existingMembership.state != MembershipState.REMOVED) {
          throw IamException(IamErrorCode.MEMBERSHIP_CONFLICT, "Membership already exists for this identity on the tenant")
        }
        if (existingMembership?.state == MembershipState.REMOVED) {
          throw IamException(IamErrorCode.MEMBERSHIP_CONFLICT, "A removed membership cannot be reopened")
        }

        val membershipId = membershipIds.next()
        if (identityMappings.findByProductAndSubject(productId, subject) == null) {
          identityMappings.save(ProductIdentityMapping(productId = productId, subject = subject, membershipId = membershipId))
        }

        val membership =
          Membership(
            membershipId = membershipId,
            productId = productId,
            tenantId = tenant,
            externalId = subject,
            roles = requestedRoles,
            state = if (identityCreated) MembershipState.INVITED else MembershipState.ACTIVE,
            origin = MembershipOrigin.GRANTED,
            securityIdentifiers = setOf(subject),
            username = profileUsername,
            firstName = firstName,
            lastName = lastName,
            phoneNumber = phone,
            email = email,
            createdAt = clock.instant(),
          )
        memberships.save(membership)
        applyProductAccess(caller, productId, subject, command.productAccess)

        val invitationSent =
          if (command.sendInvitation && invitations.available()) {
            invitations.send(
              CollaboratorInvitation(
                productId = productId,
                tenantId = tenant,
                email = email,
                displayName = listOf(firstName, lastName).joinToString(" "),
                loginUsername = loginUsername,
                productDisplayName = productId,
              ),
            )
          } else {
            false
          }

        if (invitationSent) temporaryPassword = null

        log.info(
          "iam.collaborator.created product={} tenant={} membershipId={} identityCreated={} invitationSent={}",
          productId,
          tenant,
          membershipId,
          identityCreated,
          invitationSent,
        )

        CreatedCollaborator(
          membership = membership.normalized(),
          loginUsername = loginUsername,
          identityCreated = identityCreated,
          invitationSent = invitationSent,
          temporaryPassword = if (identityCreated && !invitationSent) temporaryPassword else null,
        )
      }
    } catch (ex: Exception) {
      if (identityCreated) {
        runCatching { identities.deleteProvisionedUser(client, loginUsername) }
          .onFailure { log.warn("iam.collaborator.identity_rollback_failed product={} tenant={}", productId, tenant) }
      }
      throw ex
    }
  }

  private fun ensureUniqueProfile(productId: String, tenantId: String, username: String, email: String) {
    val taken = memberships.listByTenant(productId, tenantId).filter { it.state != MembershipState.REMOVED }
    if (taken.any { it.username.equals(username, ignoreCase = true) }) {
      throw IamException(IamErrorCode.MEMBERSHIP_CONFLICT, "Username already exists on this tenant")
    }
    if (taken.any { it.email.equals(email, ignoreCase = true) }) {
      throw IamException(IamErrorCode.MEMBERSHIP_CONFLICT, "Email already exists on this tenant")
    }
  }

  private fun applyProductAccess(
    caller: UserTokenClaims,
    sourceProductId: String,
    subject: String,
    productAccess: List<CollaboratorProductAccess>,
  ) {
    if (productAccess.isEmpty()) return
    productAccess.forEach { access ->
      val target =
        access.targetProductId.trim().lowercase().takeIf { it.isNotEmpty() }
          ?: throw IamException(IamErrorCode.INVALID_REQUEST, "targetProductId is required")
      if (target == sourceProductId) return@forEach
      val grant = ProductGrant(productGlobal = access.productGlobal, tenantIds = access.tenantIds.map { it.trim() }.filter { it.isNotEmpty() }.toSet())
      if (!grant.productGlobal && grant.tenantIds.isEmpty()) return@forEach
      productGrants.replace(caller, ProductGrantKey(sourceProductId, subject, target), grant)
    }
  }

  private fun requireRoles(rolesInput: Set<String>): Set<String> {
    val normalized = MembershipRules.normalizeRoles(rolesInput)
    if (normalized.isEmpty()) throw IamException(IamErrorCode.INVALID_REQUEST, "At least one role is required")
    return normalized
  }

  private fun ensureKnownRoles(productId: String, requestedRoles: Set<String>) {
    val unknown = requestedRoles.filterNot { roles.knowsRole(productId, it) }
    if (unknown.isNotEmpty()) throw IamException(IamErrorCode.UNKNOWN_ROLE, "Role is not registered for the product")
  }

  private fun resolveHumanProductId(claims: UserTokenClaims): String =
    actingProduct?.resolve(claims)
      ?: run {
        if (claims.tokenUse != "access") throw IamException(IamErrorCode.INVALID_TOKEN_USE, "JWT token_use must be access")
        val clientId = claims.clientId?.trim().orEmpty()
        if (machineClients.productCodeForMachineClient(clientId) != null) {
          throw IamException(IamErrorCode.INVALID_CLIENT_TYPE, "Collaborator administration requires a human access token")
        }
        humanClients.productCodeForHumanClient(clientId)?.trim()?.lowercase()
          ?: throw IamException(IamErrorCode.UNKNOWN_CLIENT, "Unknown human client_id")
      }

  private fun resolveCaller(claims: UserTokenClaims, tenantId: String): Actor {
    val productId = resolveHumanProductId(claims)
    val subject = claims.subject.trim()
    if (subject.isEmpty()) throw IamException(IamErrorCode.INVALID_REQUEST, "Token subject is required")
    val membership =
      memberships.findByExternalId(productId, tenantId.trim(), subject)
        ?: throw IamException(IamErrorCode.ACCESS_DENIED, "Caller has no membership on this tenant")
    return Actor(productId, membership.membershipId, subject)
  }

  private fun requirePrincipal(actor: Actor, tenantId: String) {
    val principal =
      roles.principalRole(actor.productId)?.trim().orEmpty().takeIf { roles.knowsRole(actor.productId, it) }
        ?: throw IamException(IamErrorCode.MEMBERSHIP_CONFLICT, "The product has no principal role")
    val membership = memberships.findByExternalId(actor.productId, tenantId, actor.externalId)
    if (membership == null || membership.state != MembershipState.ACTIVE || principal !in membership.roles) {
      throw IamException(IamErrorCode.ACCESS_DENIED, "Only an active principal can create collaborators")
    }
  }

  private fun requireText(value: String, field: String): String {
    val normalized = value.trim()
    if (normalized.isEmpty()) throw IamException(IamErrorCode.INVALID_REQUEST, "$field is required")
    return normalized
  }

  private data class Actor(val productId: String, val membershipId: String, val externalId: String)

  companion object {
    private val log = LoggerFactory.getLogger(CollaboratorService::class.java)
    private val random = SecureRandom()

    fun generateTemporaryPassword(): String {
      val chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#$%"
      return (1..16).map { chars[random.nextInt(chars.length)] }.joinToString("")
    }
  }
}