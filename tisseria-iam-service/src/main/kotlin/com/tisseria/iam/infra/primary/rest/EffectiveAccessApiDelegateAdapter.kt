package com.tisseria.iam.infra.primary.rest

import com.tisseria.iam.domain.api.ResolveEffectiveAccessApi
import com.tisseria.iam.generated.api.EffectiveAccessApiDelegate
import com.tisseria.iam.generated.model.AccessContextResponse
import com.tisseria.iam.infra.converter.EffectiveAccessOpenApiConverter
import com.tisseria.iam.infra.security.toUserTokenClaims
import org.springframework.http.CacheControl
import org.springframework.http.ResponseEntity
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.stereotype.Service

@Service
class EffectiveAccessApiDelegateAdapter(
  private val resolveEffectiveAccessApi: ResolveEffectiveAccessApi,
  private val openApiConverter: EffectiveAccessOpenApiConverter,
) : EffectiveAccessApiDelegate {

  override fun getMyAccessContext(tenantId: String): ResponseEntity<AccessContextResponse> {
    val context = resolveEffectiveAccessApi.resolveForHuman(currentJwt().token.toUserTokenClaims(), tenantId)
    return ResponseEntity.ok()
      .cacheControl(CacheControl.noStore())
      .body(openApiConverter.convert(context))
  }

  override fun getMembershipAccessContext(membershipId: String, tenantId: String): ResponseEntity<AccessContextResponse> {
    val context =
      resolveEffectiveAccessApi.resolveForMachine(
        callerClaims = currentJwt().token.toUserTokenClaims(),
        targetMembershipId = membershipId,
        tenantId = tenantId,
      )
    return ResponseEntity.ok()
      .cacheControl(CacheControl.noStore())
      .body(openApiConverter.convert(context))
  }

  private fun currentJwt(): JwtAuthenticationToken {
    val authentication = SecurityContextHolder.getContext().authentication
    require(authentication is JwtAuthenticationToken) {
      "Expected JWT authentication"
    }
    return authentication
  }
}