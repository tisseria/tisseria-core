package com.tisseria.gateway.infra.registry

import com.github.benmanes.caffeine.cache.Cache
import com.tisseria.gateway.infra.iam.IamInternalClient
import org.springframework.stereotype.Component

@Component
class CachedIdentityResolver(
  private val identityCache: Cache<String, ResolvedIdentity>,
  private val iamInternalClient: IamInternalClient,
) {

  fun resolve(productId: String, subject: String): ResolvedIdentity? {
    val normalizedProduct = productId.trim().lowercase()
    val normalizedSubject = subject.trim()
    if (normalizedProduct.isEmpty() || normalizedSubject.isEmpty()) {
      return null
    }
    val cacheKey = "$normalizedProduct:$normalizedSubject"
    identityCache.getIfPresent(cacheKey)?.let { return it }
    if (!iamInternalClient.canCallIam()) {
      return null
    }
    val resolved = iamInternalClient.resolveIdentity(normalizedProduct, normalizedSubject) ?: return null
    identityCache.put(cacheKey, resolved)
    return resolved
  }
}