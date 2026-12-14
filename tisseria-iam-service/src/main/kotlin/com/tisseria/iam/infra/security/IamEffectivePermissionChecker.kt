package com.tisseria.iam.infra.security

import com.tisseria.iam.domain.api.ProductGrantApi
import com.tisseria.iam.domain.api.ProductGrantKey
import com.tisseria.iam.domain.api.ResolveEffectiveAccessApi
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.AccessContext
import com.tisseria.iam.lib.authz.EffectivePermissionChecker
import com.tisseria.securitycatalog.permissions.TisseriaPermissions
import com.tisseria.iam.lib.authz.PermissionMatch
import org.slf4j.LoggerFactory
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.stereotype.Component

@Component
class IamEffectivePermissionChecker(
  private val resolveEffectiveAccessApi: ResolveEffectiveAccessApi,
  private val productGrants: ProductGrantApi,
) : EffectivePermissionChecker {

  override fun assertGranted(required: Set<String>, tenantId: String, allowWithoutMembership: Boolean, match: PermissionMatch) {
    val authentication = SecurityContextHolder.getContext().authentication
    check(authentication is JwtAuthenticationToken) { "Expected JWT authentication" }
    val context =
      try {
        resolveEffectiveAccessApi.resolveForHuman(authentication.token.toUserTokenClaims(), tenantId)
      } catch (ex: IamException) {
        if (allowWithoutMembership && ex.code == IamErrorCode.ACCESS_DENIED) {
          return
        }
        throw ex
      }
    assertPermissions(context, required, match)
  }

  override fun assertGrantedForProduct(required: Set<String>, tenantId: String, productId: String, match: PermissionMatch) {
    val authentication = SecurityContextHolder.getContext().authentication
    if (authentication !is JwtAuthenticationToken || !authentication.isAuthenticated) {
      throw IamException(IamErrorCode.ACCESS_DENIED, "Expected authenticated JWT")
    }
    val claims = authentication.token.toUserTokenClaims()
    val context = resolveEffectiveAccessApi.resolveForHuman(claims, tenantId)
    val normalizedTarget = productId.trim().lowercase()
    if (context.productId != normalizedTarget &&
      !productGrants.allows(claims, normalizedTarget, tenantId)
    ) {
      throw IamException(IamErrorCode.ACCESS_DENIED, "Target product is not eligible for this tenant")
    }
    assertPermissions(context, required, match)
  }

  override fun assertGrantAdministration(
    required: Set<String>,
    match: PermissionMatch,
    sourceProductId: String,
    subject: String,
    targetProductId: String,
  ) {
    val authentication = SecurityContextHolder.getContext().authentication
    if (authentication !is JwtAuthenticationToken || !authentication.isAuthenticated) {
      throw IamException(IamErrorCode.ACCESS_DENIED, "Expected authenticated JWT")
    }
    productGrants.assertAdministrationScope(
      authentication.token.toUserTokenClaims(),
      ProductGrantKey(sourceProductId.trim().lowercase(), subject.trim(), targetProductId.trim().lowercase()),
    )
    if (required != GRANT_ADMINISTRATION || match != PermissionMatch.ANY) {
      throw IamException(IamErrorCode.ACCESS_DENIED, "Invalid grant administration permission policy")
    }
  }

  override fun assertProductEligible(tenantId: String?, productId: String) {
    val authentication = SecurityContextHolder.getContext().authentication
    if (authentication !is JwtAuthenticationToken || !authentication.isAuthenticated) {
      throw IamException(IamErrorCode.ACCESS_DENIED, "Expected authenticated JWT")
    }
    val claims = authentication.token.toUserTokenClaims()
    val normalizedTarget = productId.trim().lowercase()
    if (tenantId == null) {
      if (!productGrants.allows(claims, normalizedTarget, null)) {
        throw IamException(IamErrorCode.ACCESS_DENIED, "Target product is not eligible")
      }
      return
    }
    val context = resolveEffectiveAccessApi.resolveForHuman(claims, tenantId)
    if (context.productId == normalizedTarget) return
    if (!productGrants.allows(claims, normalizedTarget, tenantId)) {
      throw IamException(IamErrorCode.ACCESS_DENIED, "Target product is not eligible")
    }
  }

  private fun assertPermissions(context: AccessContext, required: Set<String>, match: PermissionMatch) {
    val missing = required.filter { it !in context.effectivePermissions }
    val granted = required.isNotEmpty() && when (match) {
      PermissionMatch.ALL -> missing.isEmpty()
      PermissionMatch.ANY -> missing.size < required.size
    }
    if (!granted) {
      log.warn(
        "authz.permission.denied product={} permission={}",
        context.productId,
        missing.joinToString(","),
      )
      throw IamException(IamErrorCode.ACCESS_DENIED, "Missing effective permission")
    }
  }

  companion object {
    private val log = LoggerFactory.getLogger(IamEffectivePermissionChecker::class.java)
    private val GRANT_ADMINISTRATION = setOf(
      TisseriaPermissions.CROSS_PRODUCT_GLOBAL_GRANTS_MANAGE,
      TisseriaPermissions.CROSS_PRODUCT_TENANT_GRANTS_MANAGE,
    )
  }
}
