package com.tisseria.iam.infra.primary.rest

import com.tisseria.iam.domain.api.ProductRoleApi
import com.tisseria.iam.generated.api.ProductRolesApiDelegate
import com.tisseria.iam.generated.model.CreateProductRoleRequest
import com.tisseria.iam.generated.model.ProductRoleListResponse
import com.tisseria.iam.generated.model.ProductRoleResponse
import com.tisseria.iam.generated.model.ReplaceProductRoleRequest
import com.tisseria.iam.infra.converter.ProductRoleOpenApiConverter
import com.tisseria.securitycatalog.permissions.TisseriaPermissions
import com.tisseria.iam.infra.security.toUserTokenClaims
import com.tisseria.iam.lib.authz.RequireAllEffectivePermissions
import org.springframework.http.ResponseEntity
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.stereotype.Service

@Service
class ProductRoleApiDelegateAdapter(
  private val productRoleApi: ProductRoleApi,
  private val openApiConverter: ProductRoleOpenApiConverter,
) : ProductRolesApiDelegate {

  @RequireAllEffectivePermissions(TisseriaPermissions.ROLES_READ)
  override fun listProductRoles(tenantId: String): ResponseEntity<ProductRoleListResponse> {
    val roles = productRoleApi.list(currentJwt().token.toUserTokenClaims())
    return ResponseEntity.ok(openApiConverter.convertList(roles))
  }

  @RequireAllEffectivePermissions(TisseriaPermissions.ROLES_CREATE)
  override fun createProductRole(
    tenantId: String,
    createProductRoleRequest: CreateProductRoleRequest,
  ): ResponseEntity<ProductRoleResponse> {
    val role =
      productRoleApi.create(
        caller = currentJwt().token.toUserTokenClaims(),
        code = createProductRoleRequest.code,
        name = createProductRoleRequest.name,
        description = createProductRoleRequest.description.orEmpty(),
        permissions = createProductRoleRequest.permissions,
      )
    return ResponseEntity.ok(openApiConverter.convert(role))
  }

  @RequireAllEffectivePermissions(TisseriaPermissions.ROLES_READ)
  override fun getProductRole(tenantId: String, roleCode: String): ResponseEntity<ProductRoleResponse> {
    val role = productRoleApi.get(currentJwt().token.toUserTokenClaims(), roleCode)
    return ResponseEntity.ok(openApiConverter.convert(role))
  }

  @RequireAllEffectivePermissions(TisseriaPermissions.ROLES_EDIT)
  override fun replaceProductRole(
    tenantId: String,
    roleCode: String,
    replaceProductRoleRequest: ReplaceProductRoleRequest,
  ): ResponseEntity<ProductRoleResponse> {
    val role =
      productRoleApi.replace(
        caller = currentJwt().token.toUserTokenClaims(),
        roleCode = roleCode,
        name = replaceProductRoleRequest.name,
        description = replaceProductRoleRequest.description.orEmpty(),
        permissions = replaceProductRoleRequest.permissions,
      )
    return ResponseEntity.ok(openApiConverter.convert(role))
  }

  private fun currentJwt(): JwtAuthenticationToken {
    val authentication = SecurityContextHolder.getContext().authentication
    check(authentication is JwtAuthenticationToken) { "Expected JWT authentication" }
    return authentication
  }
}
