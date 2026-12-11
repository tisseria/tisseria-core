package com.tisseria.iam.infra.converter

import com.tisseria.iam.domain.api.CollaboratorProductAccessView
import com.tisseria.iam.domain.api.CollaboratorRoleOptionView
import com.tisseria.iam.generated.model.CollaboratorProductAccessResponse
import com.tisseria.iam.generated.model.CollaboratorProductAccessSummary
import com.tisseria.iam.generated.model.CollaboratorProductEntry
import com.tisseria.iam.generated.model.CollaboratorRoleOption
import com.tisseria.iam.generated.model.CollaboratorTenantAccess
import com.tisseria.iam.generated.model.TargetProductRoleListResponse
import org.springframework.stereotype.Component

@Component
class CollaboratorProductAccessOpenApiConverter {
  fun toRoleList(productId: String, roles: List<CollaboratorRoleOptionView>): TargetProductRoleListResponse =
    TargetProductRoleListResponse(
      productId = productId,
      roles = roles.map { CollaboratorRoleOption(code = it.code, name = it.name) },
    )

  fun toResponse(view: CollaboratorProductAccessView): CollaboratorProductAccessResponse =
    CollaboratorProductAccessResponse(
      sourceProductId = view.sourceProductId,
      subject = view.subject,
      summary = CollaboratorProductAccessSummary(
        accessibleProducts = view.summary.accessibleProducts,
        authorizedTenants = view.summary.authorizedTenants,
        assignedRoles = view.summary.assignedRoles,
      ),
      products = view.products.map { product ->
        CollaboratorProductEntry(
          productId = product.productId,
          displayName = product.displayName,
          productGlobal = product.productGlobal,
          accessibleTenantCount = product.accessibleTenantCount,
          totalTenantCount = product.totalTenantCount,
          availableRoles = product.availableRoles.map { role ->
            CollaboratorRoleOption(code = role.code, name = role.name)
          },
          tenants = product.tenants.map { tenant ->
            CollaboratorTenantAccess(
              tenantId = tenant.tenantId,
              enabled = tenant.enabled,
              membershipId = tenant.membershipId,
              membershipState = tenant.membershipState?.name,
              roles = tenant.roles,
            )
          },
        )
      },
    )
}
