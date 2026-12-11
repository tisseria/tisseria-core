package com.tisseria.iam.domain.api

import com.tisseria.iam.domain.model.MembershipState
import com.tisseria.iam.domain.model.UserTokenClaims

data class CollaboratorProductAccessSummaryView(
  val accessibleProducts: Int,
  val authorizedTenants: Int,
  val assignedRoles: Int,
)

data class CollaboratorRoleOptionView(
  val code: String,
  val name: String,
)

data class CollaboratorTenantAccessView(
  val tenantId: String,
  val enabled: Boolean,
  val membershipId: String?,
  val membershipState: MembershipState?,
  val roles: List<String>,
)

data class CollaboratorProductEntryView(
  val productId: String,
  val displayName: String,
  val productGlobal: Boolean,
  val accessibleTenantCount: Int,
  val totalTenantCount: Int,
  val availableRoles: List<CollaboratorRoleOptionView>,
  val tenants: List<CollaboratorTenantAccessView>,
)

data class CollaboratorProductAccessView(
  val sourceProductId: String,
  val subject: String,
  val summary: CollaboratorProductAccessSummaryView,
  val products: List<CollaboratorProductEntryView>,
)

interface CollaboratorProductAccessApi {
  fun listTargetRoles(
    caller: UserTokenClaims,
    tenantId: String,
    targetProductId: String,
  ): List<CollaboratorRoleOptionView>

  fun get(caller: UserTokenClaims, tenantId: String, subject: String): CollaboratorProductAccessView

  fun updateTenantAccess(
    caller: UserTokenClaims,
    tenantId: String,
    subject: String,
    targetProductId: String,
    targetTenantId: String,
    enabled: Boolean,
    roles: Set<String>,
  ): CollaboratorProductAccessView
}
