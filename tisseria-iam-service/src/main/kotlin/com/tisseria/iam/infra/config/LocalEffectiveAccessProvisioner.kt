package com.tisseria.iam.infra.config

import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.domain.model.MembershipOrigin
import com.tisseria.iam.domain.model.MembershipState
import com.tisseria.iam.domain.model.ProductIdentityMapping
import com.tisseria.iam.domain.model.ProductRole
import com.tisseria.iam.domain.model.RolePermission
import com.tisseria.iam.domain.spi.MembershipRepositorySpi
import com.tisseria.iam.domain.spi.RoleRepositorySpi
import com.tisseria.iam.infra.secondary.inmemory.InMemoryProductIdentityMappingStore
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Component

@Component
@Profile("local")
class LocalEffectiveAccessProvisioner(
  private val properties: LocalEffectiveAccessProperties,
  private val identityStore: InMemoryProductIdentityMappingStore,
  private val memberships: MembershipRepositorySpi,
  private val roles: RoleRepositorySpi,
) : com.tisseria.iam.domain.spi.LocalHumanAccessProvisioner {

  override fun ensureHumanPrincipal(productId: String, cognitoSubject: String) {
    val normalizedProduct = productId.trim().lowercase()
    val subject = cognitoSubject.trim()
    if (subject.isEmpty()) {
      return
    }
    val existing = identityStore.findByProductAndSubject(normalizedProduct, subject)
    val userId =
      existing?.userId?.trim()?.takeIf { it.isNotEmpty() }
        ?: stableUserId(subject)
    if (existing == null) {
      identityStore.register(
        ProductIdentityMapping(
          productId = normalizedProduct,
          subject = subject,
          userId = userId,
          active = true,
        ),
      )
    }
    ensureDemoRole(normalizedProduct)
    val tenantId = properties.demoTenantId.trim()
    if (memberships.findMembership(normalizedProduct, tenantId, userId) == null) {
      memberships.save(
        Membership(
          membershipId = "mbr-$userId",
          productId = normalizedProduct,
          tenantId = tenantId,
          userId = userId,
          roles = setOf(properties.demoRole),
          state = MembershipState.ACTIVE,
          origin = MembershipOrigin.GRANTED,
          securityIdentifiers = setOf(subject),
        ),
      )
    }
  }

  private fun ensureDemoRole(productId: String) {
    val code = properties.demoRole.trim()
    if (code.isEmpty() || roles.find(productId, code) != null) {
      return
    }
    roles.save(
      ProductRole(
        productId = productId,
        code = code,
        name = code,
        description = "Local backoffice",
        permissions = properties.demoPermissions.map { RolePermission(code = it) },
        catalogVersion = "",
      ),
    )
  }

  private fun stableUserId(subject: String): String {
    val compact = subject.filter { it.isLetterOrDigit() }.take(32)
    return "user-${compact.ifEmpty { "local" }}"
  }
}