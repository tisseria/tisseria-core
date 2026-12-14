package com.tisseria.iam.testutil.fluent

import com.tisseria.iam.domain.model.CallerType
import com.tisseria.iam.domain.model.ProductIdentityMapping
import com.tisseria.iam.domain.model.RegisteredClient
import org.assertj.core.api.Assertions.assertThat

class ClientRegistryTesterResult(
  private val clients: List<RegisteredClient>,
) {
  fun assertContains(clientId: String, productId: String, callerType: CallerType): ClientRegistryTesterResult {
    assertThat(clients).contains(RegisteredClient(clientId, productId, callerType))
    return this
  }

  fun assertAllProductIdsLowercase(): ClientRegistryTesterResult {
    assertThat(clients).allSatisfy { client ->
      assertThat(client.productId).isEqualTo(client.productId.lowercase())
    }
    return this
  }
}

class ResolvedIdentityTesterResult(
  private val mapping: ProductIdentityMapping,
) {
  fun assertResolved(
    productId: String,
    subject: String,
    membershipId: String,
    tenantId: String,
  ): ResolvedIdentityTesterResult {
    assertThat(mapping.productId).isEqualTo(productId)
    assertThat(mapping.subject).isEqualTo(subject)
    assertThat(mapping.membershipId).isEqualTo(membershipId)
    assertThat(mapping.tenantId).isEqualTo(tenantId)
    return this
  }
}
