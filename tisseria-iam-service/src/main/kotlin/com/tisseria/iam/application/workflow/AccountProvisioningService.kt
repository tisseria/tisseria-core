package com.tisseria.iam.application.workflow

import com.tisseria.iam.domain.api.AccountProvisioningApi
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.ContactRules
import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.domain.model.MembershipOrigin
import com.tisseria.iam.domain.model.MembershipState
import com.tisseria.iam.domain.model.ProductIdentityMapping
import com.tisseria.iam.domain.model.ProvisionedAccount
import com.tisseria.iam.domain.model.UserTokenClaims
import com.tisseria.iam.domain.spi.AccountIdGeneratorSpi
import com.tisseria.iam.domain.spi.AccountReferenceStoreSpi
import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi
import com.tisseria.iam.domain.spi.HumanLoginClientRegistrySpi
import com.tisseria.iam.domain.spi.IdentityProviderPort
import com.tisseria.iam.domain.spi.MachineClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MembershipIdGeneratorSpi
import com.tisseria.iam.domain.spi.MembershipRepositorySpi
import com.tisseria.iam.domain.spi.ProductIdentityMappingSpi
import com.tisseria.iam.domain.spi.ProductRoleCatalogSpi
import org.slf4j.LoggerFactory

class AccountProvisioningService(
  private val humanClients: HumanClientProductRegistrySpi,
  private val machineClients: MachineClientProductRegistrySpi,
  private val loginClients: HumanLoginClientRegistrySpi,
  private val identities: IdentityProviderPort,
  private val identityMappings: ProductIdentityMappingSpi,
  private val memberships: MembershipRepositorySpi,
  private val roles: ProductRoleCatalogSpi,
  private val references: AccountReferenceStoreSpi,
  private val accountIds: AccountIdGeneratorSpi,
  private val membershipIds: MembershipIdGeneratorSpi,
) : AccountProvisioningApi {

  override fun open(
    caller: UserTokenClaims,
    username: String,
    email: String,
    password: String,
    consumerReference: String,
    membershipUsername: String?,
    firstName: String?,
    lastName: String?,
    phoneNumber: String?,
  ): ProvisionedAccount {
    val productId = resolveProduct(caller)
    val reference = required(consumerReference, "consumerReference")
    val profile = if (listOf(membershipUsername, firstName, lastName, phoneNumber).any { it != null }) {
      Profile(
        required(membershipUsername.orEmpty(), "membershipUsername"),
        required(firstName.orEmpty(), "firstName"),
        required(lastName.orEmpty(), "lastName"),
        ContactRules.phone(phoneNumber),
      )
    } else null
    references.find(productId, reference)?.let { existing ->
      if (ensureMembership(existing, profile)) {
        log.info(
          "iam.account.membership_resumed product={} tenant={} membershipId={} reference={}",
          existing.productId,
          existing.tenantId,
          existing.membershipId,
          existing.consumerReference,
        )
      } else {
        log.info(
          "iam.account.reused product={} tenant={} membershipId={} reference={}",
          existing.productId,
          existing.tenantId,
          existing.membershipId,
          existing.consumerReference,
        )
      }
      return existing
    }
    val normalizedUser = required(username, "username")
    val normalizedEmail = ContactRules.email(email)
    required(password, "password")
    val client =
      loginClients.loginClientForProduct(productId)
        ?: throw IamException(IamErrorCode.UNKNOWN_PRODUCT, "Unknown or unconfigured product")
    val principal = principalRole(productId)
    val subject = identities.openHumanIdentity(client, normalizedUser, password, normalizedEmail)
    val membershipId = membershipIds.next()
    val account =
      ProvisionedAccount(
        productId = productId,
        tenantId = allocateTenantId(productId),
        membershipId = membershipId,
        subject = subject,
        consumerReference = reference,
        role = principal,
        origin = MembershipOrigin.ACCOUNT_OPENING,
      )
    identityMappings.save(
      ProductIdentityMapping(
        productId = account.productId,
        subject = account.subject,
        membershipId = account.membershipId,
      ),
    )
    references.save(account)
    ensureMembership(account, profile)
    log.info(
      "iam.account.provisioned product={} tenant={} membershipId={} reference={}",
      account.productId,
      account.tenantId,
      account.membershipId,
      account.consumerReference,
    )
    return account
  }

  private fun allocateTenantId(productId: String): String {
    repeat(8) {
      val candidate = accountIds.nextTenantId()
      if (!references.occupiesTenant(productId, candidate) && memberships.listByTenant(productId, candidate).isEmpty()) {
        return candidate
      }
    }
    throw IamException(IamErrorCode.MEMBERSHIP_CONFLICT, "Could not allocate a tenant id")
  }

  private fun resolveProduct(caller: UserTokenClaims): String {
    if (caller.tokenUse != "access") {
      throw IamException(IamErrorCode.INVALID_TOKEN_USE, "JWT token_use must be access")
    }
    val clientId = caller.clientId?.trim().orEmpty()
    if (clientId.isEmpty()) {
      throw IamException(IamErrorCode.UNKNOWN_CLIENT, "JWT client_id is required")
    }
    if (humanClients.productCodeForHumanClient(clientId) != null) {
      log.warn("iam.account.rejected reason=human_token")
      throw IamException(IamErrorCode.INVALID_CLIENT_TYPE, "Account opening requires a machine access token")
    }
    val productId =
      machineClients.productCodeForMachineClient(clientId)?.trim()?.lowercase()
        ?: throw IamException(IamErrorCode.UNKNOWN_CLIENT, "Unknown machine client_id")
    if (SCOPE !in caller.scopes) {
      log.warn("iam.account.rejected reason=scope product={}", productId)
      throw IamException(IamErrorCode.INSUFFICIENT_SCOPE, "Missing scope $SCOPE")
    }
    return productId
  }

  private data class Profile(val username: String, val firstName: String, val lastName: String, val phoneNumber: String?)

  private fun ensureMembership(account: ProvisionedAccount, profile: Profile?): Boolean {
    if (memberships.findByExternalId(account.productId, account.tenantId, account.subject) != null) {
      return false
    }
    memberships.save(
      Membership(
        membershipId = account.membershipId,
        productId = account.productId,
        tenantId = account.tenantId,
        externalId = account.subject,
        roles = setOf(account.role),
        state = MembershipState.ACTIVE,
        origin = MembershipOrigin.ACCOUNT_OPENING,
        securityIdentifiers = setOf(account.subject),
        username = profile?.username,
        firstName = profile?.firstName,
        lastName = profile?.lastName,
        phoneNumber = profile?.phoneNumber,
      ),
    )
    return true
  }

  private fun principalRole(productId: String): String {
    val role = roles.principalRole(productId)?.trim().orEmpty()
    if (role.isEmpty() || !roles.knowsRole(productId, role)) {
      log.warn("iam.account.rejected reason=principal_role_missing product={}", productId)
      throw IamException(IamErrorCode.MEMBERSHIP_CONFLICT, "The product has no principal role")
    }
    return role
  }

  private fun required(value: String, name: String): String {
    val normalized = value.trim()
    if (normalized.isEmpty()) {
      throw IamException(IamErrorCode.INVALID_REQUEST, "$name is required")
    }
    return normalized
  }

  companion object {
    const val SCOPE: String = "tisseria-iam/provisioning"
    private val log = LoggerFactory.getLogger(AccountProvisioningService::class.java)
  }
}