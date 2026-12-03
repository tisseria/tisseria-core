package com.tisseria.iam.infra.config

import com.tisseria.iam.domain.model.ActiveMembership
import com.tisseria.iam.domain.model.ProductIdentityMapping
import com.tisseria.iam.infra.secondary.inmemory.InMemoryMembershipStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryProductIdentityMappingStore
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Component

@Component
@Profile("local")
class LocalEffectiveAccessProvisioner(
  private val properties: LocalEffectiveAccessProperties,
  private val identityStore: InMemoryProductIdentityMappingStore,
  private val membershipStore: InMemoryMembershipStore,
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
    val tenantId = properties.demoTenantId.trim()
    if (membershipStore.findMembership(normalizedProduct, tenantId, userId) == null) {
      membershipStore.put(
        ActiveMembership(
          productId = normalizedProduct,
          tenantId = tenantId,
          userId = userId,
          membershipId = "mbr-$userId",
          roles = setOf(properties.demoRole),
          securityIdentifiers = setOf(subject),
        ),
      )
    }
  }

  private fun stableUserId(subject: String): String {
    val compact = subject.filter { it.isLetterOrDigit() }.take(32)
    return "user-${compact.ifEmpty { "local" }}"
  }
}