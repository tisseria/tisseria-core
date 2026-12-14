package com.tisseria.iam.lib.access

import com.tisseria.iam.lib.jwt.TisseriaJwtClaimNames
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken

/**
 * Caller of the current request, read from the internal token signed by the gateway.
 * The tenant is the one the gateway verified; a controller never takes it from the path.
 */
class CurrentAccess(
  val productId: String,
  val tenantId: String,
  val membershipId: String?,
  val subject: String,
  val accessToken: String,
) {
  override fun toString(): String =
    "CurrentAccess(productId=$productId, tenantId=$tenantId, membershipId=$membershipId, subject=$subject)"

  companion object {
    @JvmStatic
    fun current(): CurrentAccess {
      val jwt =
        (SecurityContextHolder.getContext().authentication as? JwtAuthenticationToken)?.token
          ?: throw AccessDeniedException("Expected JWT authentication")
      val tenant = jwt.getClaimAsString(TisseriaJwtClaimNames.TENANT_ID)?.trim().orEmpty()
      if (tenant.isEmpty()) throw AccessDeniedException("Missing tenant context")
      return CurrentAccess(
        productId = jwt.getClaimAsString(TisseriaJwtClaimNames.PRODUCT_ID)?.trim().orEmpty(),
        tenantId = tenant,
        membershipId = jwt.getClaimAsString(TisseriaJwtClaimNames.USER_ID)?.trim()?.takeIf { it.isNotEmpty() },
        subject = jwt.subject.orEmpty(),
        accessToken = jwt.tokenValue,
      )
    }
  }
}
