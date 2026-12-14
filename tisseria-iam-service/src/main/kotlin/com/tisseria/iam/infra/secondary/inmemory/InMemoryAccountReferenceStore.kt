package com.tisseria.iam.infra.secondary.inmemory

import com.tisseria.iam.domain.model.ProvisionedAccount
import com.tisseria.iam.domain.spi.AccountReferenceStoreSpi
import java.util.concurrent.ConcurrentHashMap
import org.springframework.stereotype.Component

@Component
class InMemoryAccountReferenceStore : AccountReferenceStoreSpi {
  private val accounts = ConcurrentHashMap<Key, ProvisionedAccount>()

  override fun find(productId: String, consumerReference: String): ProvisionedAccount? =
    accounts[Key(productId.trim().lowercase(), consumerReference.trim())]

  override fun occupiesTenant(productId: String, tenantId: String): Boolean {
    val product = productId.trim().lowercase()
    val tenant = tenantId.trim()
    return accounts.values.any { it.productId == product && it.tenantId == tenant }
  }

  override fun save(account: ProvisionedAccount) {
    val normalized =
      account.copy(
        productId = account.productId.trim().lowercase(),
        consumerReference = account.consumerReference.trim(),
      )
    accounts[Key(normalized.productId, normalized.consumerReference)] = normalized
  }

  fun clear() {
    accounts.clear()
  }

  private data class Key(val productId: String, val consumerReference: String)
}
