package com.tisseria.iam.infra.primary.rest

import com.tisseria.iam.domain.api.CollaboratorProductAccessApi
import com.tisseria.iam.domain.api.ProductGrantApi
import com.tisseria.iam.domain.api.ProductGrantKey
import com.tisseria.iam.generated.api.ProductGrantsApiDelegate
import com.tisseria.iam.generated.model.CollaboratorProductAccessResponse
import com.tisseria.iam.generated.model.ProductGrant
import com.tisseria.iam.generated.model.ProductGrantDecision
import com.tisseria.iam.generated.model.TargetProductRoleListResponse
import com.tisseria.iam.generated.model.UpdateCollaboratorTenantAccessRequest
import com.tisseria.iam.infra.converter.CollaboratorProductAccessOpenApiConverter
import com.tisseria.iam.infra.converter.ProductGrantOpenApiConverter
import com.tisseria.securitycatalog.permissions.TisseriaPermissions
import com.tisseria.iam.infra.security.toUserTokenClaims
import com.tisseria.iam.lib.authz.RequireAllEffectivePermissions
import com.tisseria.iam.lib.authz.RequireAnyEffectivePermissions
import com.tisseria.iam.lib.authz.VerifyProductEligibility
import org.springframework.http.CacheControl
import org.springframework.http.ResponseEntity
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.stereotype.Service

@Service
class ProductGrantsApiDelegateAdapter(
  private val grants: ProductGrantApi,
  private val converter: ProductGrantOpenApiConverter,
  private val collaboratorAccess: CollaboratorProductAccessApi,
  private val collaboratorAccessConverter: CollaboratorProductAccessOpenApiConverter,
) : ProductGrantsApiDelegate {
  @VerifyProductEligibility("targetProductId")
  @RequireAnyEffectivePermissions(
    TisseriaPermissions.CROSS_PRODUCT_GLOBAL_GRANTS_MANAGE,
    TisseriaPermissions.CROSS_PRODUCT_TENANT_GRANTS_MANAGE,
    allowMissingTenant = true,
  )
  override fun getProductGrant(sourceProductId: String, subject: String, targetProductId: String): ResponseEntity<ProductGrant> =
    noStore(converter.toResponse(grants.get(caller(), ProductGrantKey(sourceProductId, subject, targetProductId))))

  @VerifyProductEligibility("targetProductId")
  @RequireAnyEffectivePermissions(
    TisseriaPermissions.CROSS_PRODUCT_GLOBAL_GRANTS_MANAGE,
    TisseriaPermissions.CROSS_PRODUCT_TENANT_GRANTS_MANAGE,
    allowMissingTenant = true,
  )
  override fun replaceProductGrant(
    sourceProductId: String,
    subject: String,
    targetProductId: String,
    productGrant: ProductGrant,
  ): ResponseEntity<ProductGrant> = noStore(converter.toResponse(
    grants.replace(caller(), ProductGrantKey(sourceProductId, subject, targetProductId), converter.fromRequest(productGrant)),
  ))

  @VerifyProductEligibility("targetProductId")
  @RequireAllEffectivePermissions(TisseriaPermissions.MEMBERSHIPS_READ, allowOptionalTenant = true)
  override fun getMyProductGrantDecision(targetProductId: String, tenantId: String?): ResponseEntity<ProductGrantDecision> =
    noStore(converter.toDecision(grants.allows(caller(), targetProductId, tenantId)))

  @RequireAnyEffectivePermissions(
    TisseriaPermissions.CROSS_PRODUCT_GLOBAL_GRANTS_MANAGE,
    TisseriaPermissions.CROSS_PRODUCT_TENANT_GRANTS_MANAGE,
  )
  override fun listTargetProductRoles(tenantId: String, targetProductId: String): ResponseEntity<TargetProductRoleListResponse> {
    val roles = collaboratorAccess.listTargetRoles(caller(), tenantId, targetProductId)
    return noStore(collaboratorAccessConverter.toRoleList(targetProductId.trim().lowercase(), roles))
  }

  @RequireAnyEffectivePermissions(
    TisseriaPermissions.CROSS_PRODUCT_GLOBAL_GRANTS_MANAGE,
    TisseriaPermissions.CROSS_PRODUCT_TENANT_GRANTS_MANAGE,
  )
  override fun getCollaboratorProductAccess(
    tenantId: String,
    subject: String,
  ): ResponseEntity<CollaboratorProductAccessResponse> =
    noStore(collaboratorAccessConverter.toResponse(collaboratorAccess.get(caller(), tenantId, subject)))

  @RequireAnyEffectivePermissions(
    TisseriaPermissions.CROSS_PRODUCT_GLOBAL_GRANTS_MANAGE,
    TisseriaPermissions.CROSS_PRODUCT_TENANT_GRANTS_MANAGE,
  )
  override fun updateCollaboratorTenantAccess(
    tenantId: String,
    subject: String,
    targetProductId: String,
    targetTenantId: String,
    updateCollaboratorTenantAccessRequest: UpdateCollaboratorTenantAccessRequest,
  ): ResponseEntity<CollaboratorProductAccessResponse> =
    noStore(
      collaboratorAccessConverter.toResponse(
        collaboratorAccess.updateTenantAccess(
          caller = caller(),
          tenantId = tenantId,
          subject = subject,
          targetProductId = targetProductId,
          targetTenantId = targetTenantId,
          enabled = updateCollaboratorTenantAccessRequest.enabled,
          roles = updateCollaboratorTenantAccessRequest.roles.toSet(),
        ),
      ),
    )

  private fun caller() = (SecurityContextHolder.getContext().authentication as JwtAuthenticationToken).token.toUserTokenClaims()

  private fun <T : Any> noStore(body: T): ResponseEntity<T> = ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body)
}