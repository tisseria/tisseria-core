package com.tisseria.iam.infra.converter

import com.tisseria.iam.domain.model.ProductRole
import com.tisseria.iam.generated.model.ProductRoleListResponse
import com.tisseria.iam.generated.model.ProductRoleResponse
import com.tisseria.iam.generated.model.ProductRoleSummary
import com.tisseria.iam.generated.model.RolePermissionResponse
import org.springframework.stereotype.Component

@Component
class ProductRoleOpenApiConverter {
  fun convert(role: ProductRole): ProductRoleResponse =
    ProductRoleResponse(
      code = role.code,
      name = role.name,
      description = role.description,
      catalogVersion = role.catalogVersion,
      permissionCount = role.permissions.size,
      permissions =
        role.permissions.map { permission ->
          RolePermissionResponse(code = permission.code, commercialFeature = permission.commercialFeature)
        },
    )

  fun convertList(roles: List<ProductRole>): ProductRoleListResponse =
    ProductRoleListResponse(
      roles =
        roles.map { role ->
          ProductRoleSummary(
            code = role.code,
            name = role.name,
            description = role.description,
            permissionCount = role.permissions.size,
            state = ProductRoleSummary.State.ACTIVE,
          )
        },
    )
}
