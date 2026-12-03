package com.tisseria.iam.tester

import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.model.ProductIdentityMapping
import com.tisseria.iam.testutil.fluent.ClientRegistryTesterResult
import com.tisseria.iam.testutil.fluent.ResolvedIdentityTesterResult

interface GatewayInternalTester {
  fun clear()

  fun givenIdentityMapping(mapping: ProductIdentityMapping)

  fun listClientsAsGateway(): ClientRegistryTesterResult

  fun resolveIdentityAsGateway(productId: String, subject: String): ResolvedIdentityTesterResult

  fun assertListClientsRejectedAsHuman(expected: IamErrorCode)

  fun assertListClientsRejectedWithoutScope(expected: IamErrorCode)

  fun assertResolveIdentityFails(productId: String, subject: String, expected: IamErrorCode)
}
