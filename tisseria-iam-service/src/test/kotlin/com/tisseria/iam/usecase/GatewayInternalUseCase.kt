package com.tisseria.iam.usecase

import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.model.CallerType
import com.tisseria.iam.domain.model.ProductIdentityMapping
import com.tisseria.iam.tester.GatewayInternalTester
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

abstract class GatewayInternalUseCase {
  protected abstract val tester: GatewayInternalTester

  @BeforeEach
  fun reset() = tester.clear()

  @Test
  fun `GW-INT-01 lists registered H2M and M2M clients with lowercase productId for gateway Caffeine cache`() {
    // WHEN
    val result = tester.listClientsAsGateway()

    // THEN
    result
      .assertAllProductIdsLowercase()
      .assertContains("6e2bvc08qgssveafoh8mpgkaqa", "tisseria", CallerType.H2M)
      .assertContains("2hppfq6s3otnsknahm74e0uric", "tisseria", CallerType.M2M)
      .assertContains("escalia-human-client-01", "escalia", CallerType.H2M)
      .assertContains("escalia-machine-client-01", "escalia", CallerType.M2M)
  }

  @Test
  fun `GW-INT-02 resolves cognito subject to membershipId and the tenant of that single seat`() {
    // GIVEN
    tester.givenIdentityMapping(
      ProductIdentityMapping(
        productId = "escalia",
        subject = "cognito-sub-alice-001",
        membershipId = "mbr-alice",
        active = true,
      ),
    )

    // WHEN
    val result = tester.resolveIdentityAsGateway("ESCALIA", "cognito-sub-alice-001")

    // THEN
    result.assertResolved(
      productId = "escalia",
      subject = "cognito-sub-alice-001",
      membershipId = "mbr-alice",
      tenantId = "tenant-resolve",
    )
  }

  @Test
  fun `GW-INT-03 rejects unknown, inactive, or cross-product subject resolution with IDENTITY_NOT_FOUND`() {
    // GIVEN
    tester.givenIdentityMapping(
      ProductIdentityMapping(
        productId = "escalia",
        subject = "cognito-sub-alice-001",
        membershipId = "mbr-alice",
        active = true,
      ),
    )
    tester.givenIdentityMapping(
      ProductIdentityMapping(
        productId = "escalia",
        subject = "cognito-sub-inactive",
        membershipId = "mbr-inactive",
        active = false,
      ),
    )

    // WHEN / THEN
    tester.assertResolveIdentityFails("tisseria", "cognito-sub-alice-001", IamErrorCode.IDENTITY_NOT_FOUND)
    tester.assertResolveIdentityFails("escalia", "cognito-sub-inactive", IamErrorCode.IDENTITY_NOT_FOUND)
    tester.assertResolveIdentityFails("escalia", "unknown-subject", IamErrorCode.IDENTITY_NOT_FOUND)
  }

  @Test
  fun `GW-INT-04 rejects blank productId or subject with INVALID_REQUEST`() {
    // WHEN / THEN
    tester.assertResolveIdentityFails("   ", "cognito-sub-alice-001", IamErrorCode.INVALID_REQUEST)
    tester.assertResolveIdentityFails("escalia", "  ", IamErrorCode.INVALID_REQUEST)
  }

  @Test
  fun `GW-INT-05 rejects human tokens on internal gateway endpoints`() {
    // WHEN / THEN
    tester.assertListClientsRejectedAsHuman(IamErrorCode.INVALID_CLIENT_TYPE)
  }

  @Test
  fun `GW-INT-06 rejects machine tokens without gateway internal scope`() {
    // WHEN / THEN
    tester.assertListClientsRejectedWithoutScope(IamErrorCode.INSUFFICIENT_SCOPE)
  }
}