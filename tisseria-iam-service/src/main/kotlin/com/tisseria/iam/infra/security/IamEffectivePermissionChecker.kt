package com.tisseria.iam.infra.security

import com.tisseria.iam.domain.api.ResolveEffectiveAccessApi
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.lib.authz.EffectivePermissionChecker
import org.slf4j.LoggerFactory
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.stereotype.Component

@Component
class IamEffectivePermissionChecker(
  private val resolveEffectiveAccessApi: ResolveEffectiveAccessApi,
) : EffectivePermissionChecker {

  override fun assertGranted(required: Set<String>, tenantId: String, allowWithoutMembership: Boolean) {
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
    val missing = required.filter { it !in context.effectivePermissions }
    if (missing.isNotEmpty()) {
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
  }
}
