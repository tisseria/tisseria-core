package com.tisseria.iam.infra.primary.rest

import com.tisseria.iam.domain.api.CollaboratorApi
import com.tisseria.iam.generated.api.CollaboratorsApiDelegate
import com.tisseria.iam.generated.model.CreateCollaboratorRequest
import com.tisseria.iam.generated.model.CreateCollaboratorResponse
import com.tisseria.iam.infra.converter.CollaboratorOpenApiConverter
import com.tisseria.securitycatalog.permissions.TisseriaPermissions
import com.tisseria.iam.infra.security.toUserTokenClaims
import com.tisseria.iam.lib.authz.RequireAllEffectivePermissions
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.stereotype.Service

@Service
class CollaboratorApiDelegateAdapter(
  private val collaborators: CollaboratorApi,
  private val converter: CollaboratorOpenApiConverter,
) : CollaboratorsApiDelegate {
  @RequireAllEffectivePermissions(TisseriaPermissions.COLLABORATORS_CREATE)
  override fun createTenantCollaborator(
    tenantId: String,
    createCollaboratorRequest: CreateCollaboratorRequest,
  ): ResponseEntity<CreateCollaboratorResponse> {
    val created = collaborators.create(currentJwt().token.toUserTokenClaims(), tenantId, converter.toCommand(createCollaboratorRequest))
    return ResponseEntity.status(HttpStatus.CREATED).body(converter.toResponse(created))
  }

  private fun currentJwt(): JwtAuthenticationToken {
    val authentication = SecurityContextHolder.getContext().authentication
    require(authentication is JwtAuthenticationToken) { "Expected JWT authentication" }
    return authentication
  }
}