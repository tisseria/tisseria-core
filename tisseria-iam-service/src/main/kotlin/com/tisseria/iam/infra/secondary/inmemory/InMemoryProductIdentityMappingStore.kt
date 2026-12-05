package com.tisseria.iam.infra.secondary.inmemory

import com.tisseria.iam.domain.model.ProductIdentityMapping
import com.tisseria.iam.domain.spi.ProductIdentityMappingSpi
import java.util.concurrent.ConcurrentHashMap
import org.springframework.stereotype.Component

@Component
class InMemoryProductIdentityMappingStore : ProductIdentityMappingSpi {

  private val mappings = ConcurrentHashMap<Key, ProductIdentityMapping>()

  override fun findByProductAndSubject(productId: String, subject: String): ProductIdentityMapping? =
    mappings[Key(productId.trim().lowercase(), subject.trim())]

  override fun findByProductAndUserId(productId: String, userId: String): ProductIdentityMapping? {
    val product = productId.trim().lowercase()
    val user = userId.trim()
    return mappings.values.firstOrNull { it.productId == product && it.userId == user }
  }

  override fun save(mapping: ProductIdentityMapping) = register(mapping)

  fun register(mapping: ProductIdentityMapping) {
    val normalized = mapping.copy(productId = mapping.productId.trim().lowercase(), subject = mapping.subject.trim())
    mappings[Key(normalized.productId, normalized.subject)] = normalized
  }

  fun clear() {
    mappings.clear()
  }

  private data class Key(val productId: String, val subject: String)
}
