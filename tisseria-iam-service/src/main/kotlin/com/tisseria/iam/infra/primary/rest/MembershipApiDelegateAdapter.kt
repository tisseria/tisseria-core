package com.tisseria.iam.infra.primary.rest

import com.tisseria.iam.domain.api.MembershipApi
import com.tisseria.iam.generated.api.MembershipApiDelegate
import com.tisseria.iam.generated.model.CreateMembershipRequest
import com.tisseria.iam.generated.model.MembershipListResponse
import com.tisseria.iam.generated.model.MembershipResponse
import com.tisseria.iam.generated.model.PersonSeatsResponse
import com.tisseria.iam.generated.model.ReplaceMembershipRolesRequest
import com.tisseria.iam.generated.model.UpdateMembershipProfileRequest
import com.tisseria.iam.infra.converter.MembershipOpenApiConverter
import com.tisseria.securitycatalog.permissions.TisseriaPermissions
import com.tisseria.iam.infra.security.toUserTokenClaims
import com.tisseria.iam.lib.authz.RequireAllEffectivePermissions
import org.springframework.http.ResponseEntity
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.stereotype.Service

@Service
class MembershipApiDelegateAdapter(
  private val membershipApi: MembershipApi,
  private val openApiConverter: MembershipOpenApiConverter,
) : MembershipApiDelegate {

  @RequireAllEffectivePermissions(TisseriaPermissions.MEMBERSHIPS_READ)
  override fun listTenantMemberships(tenantId: String): ResponseEntity<MembershipListResponse> {
    val memberships = membershipApi.list(currentJwt().token.toUserTokenClaims(), tenantId)
    return ResponseEntity.ok(openApiConverter.convertList(memberships))
  }

  @RequireAllEffectivePermissions(TisseriaPermissions.MEMBERSHIPS_READ)
  override fun getTenantMembership(tenantId: String, membershipId: String): ResponseEntity<MembershipResponse> {
    val membership = membershipApi.get(currentJwt().token.toUserTokenClaims(), tenantId, membershipId)
    return ResponseEntity.ok(openApiConverter.convert(membership, readSignInContact = true))
  }

  @RequireAllEffectivePermissions(TisseriaPermissions.MEMBERSHIPS_CREATE, allowWithoutMembership = true)
  override fun createTenantMembership(
    tenantId: String,
    createMembershipRequest: CreateMembershipRequest,
  ): ResponseEntity<MembershipResponse> {
    val membership =
      membershipApi.create(
        caller = currentJwt().token.toUserTokenClaims(),
        tenantId = tenantId,
        externalId = createMembershipRequest.externalId,
        roles = createMembershipRequest.roles.toSet(),
      )
    return ResponseEntity.ok(openApiConverter.convert(membership))
  }

  @RequireAllEffectivePermissions(TisseriaPermissions.MEMBERSHIPS_SUSPEND)
  override fun suspendTenantMembership(tenantId: String, membershipId: String): ResponseEntity<MembershipResponse> {
    val membership = membershipApi.suspend(currentJwt().token.toUserTokenClaims(), tenantId, membershipId)
    return ResponseEntity.ok(openApiConverter.convert(membership))
  }

  @RequireAllEffectivePermissions(TisseriaPermissions.MEMBERSHIPS_ACTIVATE)
  override fun activateTenantMembership(tenantId: String, membershipId: String): ResponseEntity<MembershipResponse> {
    val membership = membershipApi.activate(currentJwt().token.toUserTokenClaims(), tenantId, membershipId)
    return ResponseEntity.ok(openApiConverter.convert(membership))
  }

  @RequireAllEffectivePermissions(TisseriaPermissions.MEMBERSHIPS_REMOVE)
  override fun removeTenantMembership(tenantId: String, membershipId: String): ResponseEntity<MembershipResponse> {
    val membership = membershipApi.remove(currentJwt().token.toUserTokenClaims(), tenantId, membershipId)
    return ResponseEntity.ok(openApiConverter.convert(membership))
  }

  @RequireAllEffectivePermissions(TisseriaPermissions.MEMBERSHIP_ROLES_EDIT)
  override fun replaceTenantMembershipRoles(
    tenantId: String,
    membershipId: String,
    replaceMembershipRolesRequest: ReplaceMembershipRolesRequest,
  ): ResponseEntity<MembershipResponse> {
    val membership =
      membershipApi.replaceRoles(
        caller = currentJwt().token.toUserTokenClaims(),
        tenantId = tenantId,
        membershipId = membershipId,
        roles = replaceMembershipRolesRequest.roles.toSet(),
      )
    return ResponseEntity.ok(openApiConverter.convert(membership))
  }

  @RequireAllEffectivePermissions(TisseriaPermissions.MEMBERSHIPS_EDIT)
  override fun updateTenantMembershipProfile(
    tenantId: String,
    membershipId: String,
    updateMembershipProfileRequest: UpdateMembershipProfileRequest,
  ): ResponseEntity<MembershipResponse> {
    val membership =
      membershipApi.updateProfile(
        caller = currentJwt().token.toUserTokenClaims(),
        tenantId = tenantId,
        membershipId = membershipId,
        firstName = updateMembershipProfileRequest.firstName,
        lastName = updateMembershipProfileRequest.lastName,
        phoneNumber = updateMembershipProfileRequest.phoneNumber,
      )
    return ResponseEntity.ok(openApiConverter.convert(membership, readSignInContact = true))
  }

  @RequireAllEffectivePermissions(TisseriaPermissions.MEMBERSHIPS_READ)
  override fun listTenantMembershipSeats(tenantId: String, membershipId: String): ResponseEntity<PersonSeatsResponse> {
    val seats = membershipApi.listSeats(currentJwt().token.toUserTokenClaims(), tenantId, membershipId)
    return ResponseEntity.ok(openApiConverter.convertSeats(seats))
  }

  private fun currentJwt(): JwtAuthenticationToken {
    val authentication = SecurityContextHolder.getContext().authentication
    require(authentication is JwtAuthenticationToken) {
      "Expected JWT authentication"
    }
    return authentication
  }
}