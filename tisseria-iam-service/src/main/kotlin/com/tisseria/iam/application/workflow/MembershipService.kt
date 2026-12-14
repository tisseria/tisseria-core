package com.tisseria.iam.application.workflow

import com.tisseria.iam.domain.api.MembershipApi
import com.tisseria.iam.domain.api.PersonSeats
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.AccessContextInvalidated
import com.tisseria.iam.domain.model.ContactRules
import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.domain.model.MembershipOrigin
import com.tisseria.iam.domain.model.MembershipState
import com.tisseria.iam.domain.model.Person
import com.tisseria.iam.domain.model.UserTokenClaims
import com.tisseria.iam.domain.spi.AccessInvalidationOutboxSpi
import com.tisseria.iam.domain.spi.PersonRepositorySpi
import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi
import com.tisseria.iam.domain.spi.InvalidationIdGeneratorSpi
import com.tisseria.iam.domain.spi.MachineClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MembershipIdGeneratorSpi
import com.tisseria.iam.domain.spi.MembershipRepositorySpi
import com.tisseria.iam.domain.spi.MembershipUnitOfWorkSpi
import com.tisseria.iam.domain.spi.ProductIdentityMappingSpi
import com.tisseria.iam.domain.spi.ProductRoleCatalogSpi
import com.tisseria.iam.domain.validator.MembershipRules
import java.time.Clock
import org.slf4j.LoggerFactory

class MembershipService(
  private val humanClients: HumanClientProductRegistrySpi,
  private val machineClients: MachineClientProductRegistrySpi,
  private val identities: ProductIdentityMappingSpi,
  private val memberships: MembershipRepositorySpi,
  private val roles: ProductRoleCatalogSpi,
  private val ids: MembershipIdGeneratorSpi,
  private val unitOfWork: MembershipUnitOfWorkSpi,
  private val invalidations: AccessInvalidationOutboxSpi,
  private val invalidationIds: InvalidationIdGeneratorSpi,
  private val clock: Clock,
  private val persons: PersonRepositorySpi,
  private val actingProduct: HumanActingProduct? = null,
) : MembershipApi {

  override fun list(caller: UserTokenClaims, tenantId: String): List<Membership> {
    val actor = resolveCaller(caller, tenantId)
    val tenant = requireId(tenantId, "tenantId")
    requireActiveMember(actor, tenant)
    return memberships.listByTenant(actor.productId, tenant)
      .filter { it.state != MembershipState.REMOVED && it.origin != MembershipOrigin.PLATFORM_GRANT }
      .sortedBy { it.membershipId }
  }

  override fun get(caller: UserTokenClaims, tenantId: String, membershipId: String): Membership {
    val actor = resolveCaller(caller, tenantId)
    val tenant = requireId(tenantId, "tenantId")
    requireActiveMember(actor, tenant)
    return requireVisible(actor.productId, tenant, requireId(membershipId, "membershipId"))
  }

  override fun create(caller: UserTokenClaims, tenantId: String, externalId: String, roles: Set<String>): Membership {
    val tenant = requireId(tenantId, "tenantId")
    val targetExternalId = requireId(externalId, "externalId")
    val productId = resolveHumanProductId(caller)
    val principal = principalRole(productId, tenant)
    val opening = activePrincipals(productId, tenant, principal).isEmpty()
    val actor =
      if (opening) {
        openingCaller(caller, productId, targetExternalId)
      } else {
        resolveCaller(caller, tenantId)
      }
    val existing = memberships.findByExternalId(productId, tenant, targetExternalId)
    if (existing != null && existing.state != MembershipState.REMOVED) {
      requireActiveMember(actor, tenant)
      return existing
    }
    if (existing?.state == MembershipState.REMOVED) {
      requireActiveMember(actor, tenant)
      reject("illegal_transition", productId, tenant)
      throw IamException(IamErrorCode.MEMBERSHIP_CONFLICT, "A removed membership cannot be reopened")
    }
    val requestedRoles = if (opening) MembershipRules.normalizeRoles(roles) else requireRoles(roles)
    val effectiveRoles = if (opening) requestedRoles + principal else requestedRoles
    ensureKnownRoles(actor.productId, tenant, effectiveRoles)
    authorizeCreate(actor, tenant, targetExternalId, opening, principal)
    val created =
      Membership(
        membershipId = ids.next(),
        productId = productId,
        tenantId = tenant,
        externalId = targetExternalId,
        roles = effectiveRoles,
        state = MembershipState.ACTIVE,
        origin = if (opening) MembershipOrigin.ACCOUNT_OPENING else MembershipOrigin.GRANTED,
        securityIdentifiers = setOf(targetExternalId),
        createdAt = clock.instant(),
      )
    memberships.save(created)
    log.info(
      "iam.membership.created product={} tenant={} membershipId={} externalId={} origin={}",
      created.productId,
      created.tenantId,
      created.membershipId,
      created.externalId,
      created.origin,
    )
    return created.normalized()
  }

  override fun suspend(caller: UserTokenClaims, tenantId: String, membershipId: String): Membership {
    val actor = resolveCaller(caller, tenantId)
    val tenant = requireId(tenantId, "tenantId")
    requirePrincipal(actor, tenant)
    val target = requireVisible(actor.productId, tenant, requireId(membershipId, "membershipId"))
    if (target.state != MembershipState.ACTIVE) {
      reject("illegal_transition", actor.productId, tenant)
      throw IamException(IamErrorCode.MEMBERSHIP_CONFLICT, "Only an active membership can be suspended")
    }
    return transition(target, MembershipState.SUSPENDED, target.roles, "iam.membership.suspended product={} tenant={} membershipId={}")
  }

  override fun activate(caller: UserTokenClaims, tenantId: String, membershipId: String): Membership {
    val actor = resolveCaller(caller, tenantId)
    val tenant = requireId(tenantId, "tenantId")
    requirePrincipal(actor, tenant)
    val target = requireVisible(actor.productId, tenant, requireId(membershipId, "membershipId"))
    if (target.state != MembershipState.SUSPENDED) {
      reject("illegal_transition", actor.productId, tenant)
      throw IamException(IamErrorCode.MEMBERSHIP_CONFLICT, "Only a suspended membership can be activated")
    }
    return transition(target, MembershipState.ACTIVE, target.roles, "iam.membership.activated product={} tenant={} membershipId={}")
  }

  override fun remove(caller: UserTokenClaims, tenantId: String, membershipId: String): Membership {
    val actor = resolveCaller(caller, tenantId)
    val tenant = requireId(tenantId, "tenantId")
    requirePrincipal(actor, tenant)
    val target = requireVisible(actor.productId, tenant, requireId(membershipId, "membershipId"))
    return transition(target, MembershipState.REMOVED, target.roles, "iam.membership.removed product={} tenant={} membershipId={}")
  }

  override fun replaceRoles(
    caller: UserTokenClaims,
    tenantId: String,
    membershipId: String,
    roles: Set<String>,
  ): Membership {
    val actor = resolveCaller(caller, tenantId)
    val tenant = requireId(tenantId, "tenantId")
    requirePrincipal(actor, tenant)
    val target = requireVisible(actor.productId, tenant, requireId(membershipId, "membershipId"))
    val requestedRoles = requireRoles(roles)
    ensureKnownRoles(actor.productId, tenant, requestedRoles)
    return transition(
      target,
      target.state,
      requestedRoles,
      "iam.membership.roles_changed product={} tenant={} membershipId={} roleCount=${requestedRoles.size}",
    )
  }

  override fun updateProfile(
    caller: UserTokenClaims,
    tenantId: String,
    membershipId: String,
    firstName: String,
    lastName: String,
    phoneNumber: String?,
  ): Membership {
    val actor = resolveCaller(caller, tenantId)
    val tenant = requireId(tenantId, "tenantId")
    requirePrincipal(actor, tenant)
    val target = requireVisible(actor.productId, tenant, requireId(membershipId, "membershipId"))
    val phone = ContactRules.phone(phoneNumber)
    val current = persons.findByExternalId(target.externalId) ?: Person(
      externalId = target.externalId,
      username = target.username,
      email = target.email,
      phoneNumber = target.phoneNumber,
      phoneVerified = target.phoneVerified,
    )
    val verified =
      when {
        phone == null -> null
        phone == current.phoneNumber -> current.phoneVerified
        else -> false
      }
    val updated =
      current.copy(
        firstName = requireId(firstName, "firstName"),
        lastName = requireId(lastName, "lastName"),
        phoneNumber = phone,
        phoneVerified = verified,
      ).normalized()
    persons.save(updated)
    memberships.listByExternalId(updated.externalId).forEach { seat ->
      memberships.save(updated.applyTo(seat))
    }
    log.info(
      "iam.person.profile_updated externalId={} seatCount={}",
      updated.externalId,
      memberships.listByExternalId(updated.externalId).size,
    )
    return memberships.findByMembershipId(target.productId, tenant, target.membershipId) ?: updated.applyTo(target)
  }

  override fun listSeats(caller: UserTokenClaims, tenantId: String, membershipId: String): PersonSeats {
    val actor = resolveCaller(caller, tenantId)
    val tenant = requireId(tenantId, "tenantId")
    requireActiveMember(actor, tenant)
    val target = requireVisible(actor.productId, tenant, requireId(membershipId, "membershipId"))
    val person =
      persons.findByExternalId(target.externalId)
        ?: Person(
          externalId = target.externalId,
          username = target.username,
          firstName = target.firstName,
          lastName = target.lastName,
          email = target.email,
          phoneNumber = target.phoneNumber,
          phoneVerified = target.phoneVerified,
        ).normalized()
    val seats =
      memberships.listByExternalId(person.externalId)
        .filter { it.state != MembershipState.REMOVED }
        .sortedWith(compareBy({ it.productId }, { it.tenantId }, { it.membershipId }))
    return PersonSeats(person, seats)
  }

  private fun transition(target: Membership, nextState: MembershipState, nextRoles: Set<String>, event: String): Membership {
    val principal = principalRole(target.productId, target.tenantId)
    val current = memberships.listByTenant(target.productId, target.tenantId)
    if (MembershipRules.wouldRemoveLastActivePrincipal(current, target.membershipId, nextState, nextRoles, principal)) {
      reject("last_principal", target.productId, target.tenantId)
      throw IamException(IamErrorCode.LAST_OWNER_PROTECTED, "The last active principal of the tenant is protected")
    }
    val updated = target.copy(state = nextState, roles = nextRoles).normalized()
    unitOfWork.write {
      memberships.save(updated)
      invalidations.append(
        AccessContextInvalidated(
          invalidationId = invalidationIds.next(),
          productId = updated.productId,
          tenantId = updated.tenantId,
          membershipId = updated.membershipId,
          occurredAt = clock.instant(),
          reason = invalidationReason(target, updated),
        ),
      )
    }
    log.info(event, updated.productId, updated.tenantId, updated.membershipId)
    return updated
  }

  private fun invalidationReason(before: Membership, after: Membership): String =
    when {
      after.state == MembershipState.REMOVED -> AccessContextInvalidated.MEMBERSHIP_REMOVED
      before.state != after.state && after.state == MembershipState.SUSPENDED ->
        AccessContextInvalidated.MEMBERSHIP_SUSPENDED
      before.state != after.state && after.state == MembershipState.ACTIVE ->
        AccessContextInvalidated.MEMBERSHIP_ACTIVATED
      else -> AccessContextInvalidated.MEMBERSHIP_ROLES_CHANGED
    }

  private fun authorizeCreate(
    actor: Caller,
    tenantId: String,
    targetExternalId: String,
    opening: Boolean,
    principal: String,
  ) {
    if (opening) {
      if (targetExternalId != actor.externalId) {
        reject("account_opening", actor.productId, tenantId)
        throw IamException(
          IamErrorCode.MEMBERSHIP_CONFLICT,
          "The account that opens a tenant must use the caller externalId",
        )
      }
      return
    }
    if (activePrincipals(actor.productId, tenantId, principal).none { it.membershipId == actor.membershipId }) {
      reject("not_principal", actor.productId, tenantId)
      throw IamException(IamErrorCode.ACCESS_DENIED, "Only an active principal can add a member")
    }
    val identity = identities.findByProductAndSubject(actor.productId, targetExternalId)
    if (identity == null || !identity.active) {
      throw IamException(IamErrorCode.IDENTITY_NOT_FOUND, "No active identity for this externalId in the product")
    }
  }

  private fun activePrincipals(productId: String, tenantId: String, principal: String): List<Membership> =
    memberships.listByTenant(productId, tenantId).filter { membership ->
      membership.state == MembershipState.ACTIVE && principal in membership.roles
    }

  private fun principalRole(productId: String, tenantId: String): String {
    val role = roles.principalRole(productId)?.trim().orEmpty()
    if (role.isEmpty() || !roles.knowsRole(productId, role)) {
      reject("principal_role_missing", productId, tenantId)
      throw IamException(IamErrorCode.MEMBERSHIP_CONFLICT, "The product has no principal role")
    }
    return role
  }

  private fun ensureKnownRoles(productId: String, tenantId: String, requestedRoles: Set<String>) {
    val unknown = requestedRoles.filterNot { roles.knowsRole(productId, it) }
    if (unknown.isNotEmpty()) {
      reject("unknown_role", productId, tenantId)
      throw IamException(IamErrorCode.UNKNOWN_ROLE, "Role is not registered for the product")
    }
  }

  private fun requireActiveMember(actor: Caller, tenantId: String): Membership {
    if (actor.membershipId.isBlank()) {
      throw IamException(IamErrorCode.ACCESS_DENIED, "Caller has no active membership on this tenant")
    }
    val membership = memberships.findByExternalId(actor.productId, tenantId, actor.externalId)
    if (membership == null || membership.state != MembershipState.ACTIVE) {
      reject("not_member", actor.productId, tenantId)
      throw IamException(IamErrorCode.ACCESS_DENIED, "Caller has no active membership on this tenant")
    }
    return membership
  }

  private fun requirePrincipal(actor: Caller, tenantId: String): Membership {
    val membership = requireActiveMember(actor, tenantId)
    val principal = principalRole(actor.productId, tenantId)
    if (principal !in membership.roles) {
      reject("not_principal", actor.productId, tenantId)
      throw IamException(IamErrorCode.ACCESS_DENIED, "Only an active principal can change memberships")
    }
    return membership
  }

  private fun requireVisible(productId: String, tenantId: String, membershipId: String): Membership {
    val membership = memberships.findByMembershipId(productId, tenantId, membershipId)
    if (membership == null || membership.state == MembershipState.REMOVED) {
      throw IamException(IamErrorCode.MEMBERSHIP_NOT_FOUND, "Membership was not found")
    }
    return membership
  }

  private fun requireRoles(roles: Set<String>): Set<String> {
    val normalized = MembershipRules.normalizeRoles(roles)
    if (normalized.isEmpty()) {
      throw IamException(IamErrorCode.INVALID_REQUEST, "At least one role is required")
    }
    return normalized
  }

  private fun requireId(value: String, name: String): String {
    val normalized = value.trim()
    if (normalized.isEmpty()) {
      throw IamException(IamErrorCode.INVALID_REQUEST, "$name is required")
    }
    return normalized
  }

  private fun openingCaller(claims: UserTokenClaims, productId: String, targetExternalId: String): Caller {
    val subject = claims.subject.trim()
    if (subject.isEmpty()) {
      throw IamException(IamErrorCode.INVALID_REQUEST, "Token subject is required")
    }
  if (subject != targetExternalId.trim()) {
      throw IamException(
        IamErrorCode.MEMBERSHIP_CONFLICT,
        "The account that opens a tenant must use the caller externalId",
      )
    }
    return Caller(productId, membershipId = "", externalId = subject)
  }

  private fun resolveHumanProductId(claims: UserTokenClaims): String =
    actingProduct?.resolve(claims)
      ?: run {
        if (claims.tokenUse != "access") {
          throw IamException(IamErrorCode.INVALID_TOKEN_USE, "JWT token_use must be access")
        }
        val clientId = claims.clientId?.trim().orEmpty()
        if (machineClients.productCodeForMachineClient(clientId) != null) {
          throw IamException(IamErrorCode.INVALID_CLIENT_TYPE, "Membership administration requires a human access token")
        }
        humanClients.productCodeForHumanClient(clientId)?.trim()?.lowercase()
          ?: throw IamException(IamErrorCode.UNKNOWN_CLIENT, "Unknown human client_id")
      }

  private fun resolveCaller(claims: UserTokenClaims, tenantId: String): Caller {
    val productId = resolveHumanProductId(claims)
    val subject = claims.subject.trim()
    if (subject.isEmpty()) {
      throw IamException(IamErrorCode.INVALID_REQUEST, "Token subject is required")
    }
    val tenant = tenantId.trim()
    val membership =
      memberships.findByExternalId(productId, tenant, subject)
        ?: throw IamException(IamErrorCode.ACCESS_DENIED, "Caller has no membership on this tenant")
    return Caller(productId, membership.membershipId, subject)
  }

  private fun reject(reason: String, productId: String, tenantId: String) {
    log.warn(
      "iam.membership.rejected reason={} product={} tenant={}",
      reason,
      productId.ifBlank { "-" },
      tenantId.ifBlank { "-" },
    )
  }

  private data class Caller(val productId: String, val membershipId: String, val externalId: String)

  companion object {
    private val log = LoggerFactory.getLogger(MembershipService::class.java)
  }
}