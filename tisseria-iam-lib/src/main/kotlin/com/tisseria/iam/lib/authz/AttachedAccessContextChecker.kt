package com.tisseria.iam.lib.authz

import com.tisseria.iam.lib.account.AccountJson
import com.tisseria.iam.lib.jwt.TisseriaJwtClaimNames
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.web.context.request.RequestContextHolder
import org.springframework.web.context.request.ServletRequestAttributes
import java.time.Instant

class AttachedAccessContextChecker(
  private val cache: AttachedAccessContextCache,
) : EffectivePermissionChecker {

  override fun assertGranted(
    required: Set<String>,
    tenantId: String,
    allowWithoutMembership: Boolean,
    match: PermissionMatch,
  ) {
    rememberAttachedHeader()
    val jwt = currentJwt() ?: throw AccessDeniedException("Expected JWT authentication")
    if (jwt.getClaimAsString(TisseriaJwtClaimNames.CALLER_TYPE) != HUMAN_CALLER) {
      throw AccessDeniedException("Missing access context")
    }
    val subject = jwt.subject?.trim().orEmpty()
    val product = jwt.getClaimAsString(TisseriaJwtClaimNames.PRODUCT_ID)?.trim()?.lowercase().orEmpty()
    val tenant = tenantId.trim()
    val line =
      if (subject.isEmpty() || product.isEmpty() || tenant.isEmpty()) {
        null
      } else {
        cache.find(product, tenant, subject)
      }
    if (line == null) {
      if (allowWithoutMembership) return
      throw AccessDeniedException("Missing access context")
    }
    if (!permits(line.effectivePermissions, required, match)) {
      throw AccessDeniedException("Missing effective permission")
    }
  }

  private fun rememberAttachedHeader() {
    val request = (RequestContextHolder.getRequestAttributes() as? ServletRequestAttributes)?.request ?: return
    val raw = request.getHeader(HEADER)?.trim().orEmpty()
    if (raw.isEmpty()) return
    val jwt = currentJwt() ?: return
    if (jwt.getClaimAsString(TisseriaJwtClaimNames.CALLER_TYPE) != HUMAN_CALLER) return
    val subject = jwt.subject?.trim().orEmpty()
    val product = jwt.getClaimAsString(TisseriaJwtClaimNames.PRODUCT_ID)?.trim()?.lowercase().orEmpty()
    if (subject.isEmpty() || product.isEmpty()) return
    val parsed = parse(raw) ?: return
    if (parsed.productId != product) return
    cache.put(product, subject, parsed)
  }

  private fun parse(json: String): AttachedAccessContext? {
    val productId = AccountJson.text(json, "productId")?.trim()?.lowercase().orEmpty()
    val tenantId = AccountJson.text(json, "tenantId")?.trim().orEmpty()
    val membershipId = AccountJson.text(json, "membershipId")?.trim().orEmpty()
    val permissions = AccountJson.stringArray(json, "effectivePermissions") ?: return null
    val validUntil = runCatching { Instant.parse(AccountJson.text(json, "validUntil").orEmpty()) }.getOrNull() ?: return null
    if (productId.isEmpty() || tenantId.isEmpty() || membershipId.isEmpty()) return null
    return AttachedAccessContext(
      productId = productId,
      tenantId = tenantId,
      membershipId = membershipId,
      effectivePermissions = permissions,
      validUntil = validUntil,
    )
  }

  private fun permits(effective: Set<String>, required: Set<String>, match: PermissionMatch): Boolean {
    if (required.isEmpty()) return false
    val missing = required.count { it !in effective }
    return when (match) {
      PermissionMatch.ALL -> missing == 0
      PermissionMatch.ANY -> missing < required.size
    }
  }

  private fun currentJwt(): Jwt? {
    val authentication = SecurityContextHolder.getContext().authentication
    return if (authentication is JwtAuthenticationToken) authentication.token else null
  }

  companion object {
    const val HEADER: String = "X-Tisseria-Access-Context"
    private const val HUMAN_CALLER: String = "H2M"
  }
}
