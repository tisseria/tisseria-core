package com.tisseria.iam.tester.integration

import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.model.AccessContext
import com.tisseria.iam.domain.model.ActiveMembership
import com.tisseria.iam.domain.model.ProductIdentityMapping
import com.tisseria.iam.domain.model.ProductPermissionCatalog
import com.tisseria.iam.domain.model.RestrictedPermission
import com.tisseria.iam.domain.model.RestrictionReason
import com.tisseria.iam.domain.model.TenantEntitlement
import com.tisseria.iam.generated.model.AccessContextResponse
import com.tisseria.iam.generated.model.RestrictedPermissionResponse
import com.tisseria.iam.infra.secondary.inmemory.InMemoryEntitlementStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryMembershipStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryPermissionCatalogStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryProductIdentityMappingStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryRolePermissionStore
import com.tisseria.iam.infra.secondary.session.InMemoryAccountSecurityStateStore
import com.tisseria.iam.infra.security.CognitoJwtClaims
import com.tisseria.iam.tester.EffectiveAccessTester
import com.tisseria.iam.testutil.MutableClock
import com.tisseria.iam.testutil.fluent.EffectiveAccessTesterResult
import java.time.Duration
import java.time.Instant
import org.hamcrest.Matchers.containsString
import org.springframework.http.HttpHeaders
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt
import org.springframework.stereotype.Component
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.header
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import tools.jackson.databind.ObjectMapper

@Component
class EffectiveAccessIntegrationTester(
  private val mockMvc: MockMvc,
  private val objectMapper: ObjectMapper,
  private val clock: MutableClock,
  private val identityStore: InMemoryProductIdentityMappingStore,
  private val membershipStore: InMemoryMembershipStore,
  private val rolePermissionStore: InMemoryRolePermissionStore,
  private val catalogStore: InMemoryPermissionCatalogStore,
  private val entitlementStore: InMemoryEntitlementStore,
  private val securityState: InMemoryAccountSecurityStateStore,
) : EffectiveAccessTester {

  override fun clear() {
    clock.reset()
    identityStore.clear()
    membershipStore.clear()
    rolePermissionStore.clear()
    catalogStore.clear()
    entitlementStore.clear()
    securityState.clear()
  }

  override fun now(): Instant = clock.instant()

  override fun advanceClock(duration: Duration) {
    clock.advance(duration)
  }

  override fun givenIdentityMapping(mapping: ProductIdentityMapping) {
    identityStore.register(mapping)
  }

  override fun givenMembership(membership: ActiveMembership) {
    membershipStore.put(membership)
  }

  override fun givenRolePermissions(productId: String, role: String, permissions: Set<String>) {
    rolePermissionStore.put(productId, role, permissions)
  }

  override fun givenCatalog(catalog: ProductPermissionCatalog) {
    catalogStore.put(catalog)
  }

  override fun givenEntitlements(productId: String, tenantId: String, entitlements: List<TenantEntitlement>) {
    entitlementStore.put(productId, tenantId, entitlements)
  }

  override fun givenUserCompromised(identifier: String) {
    securityState.markCompromised(identifier, clock.instant())
  }

  override fun givenEntitlementStoreUnavailable() {
    entitlementStore.unavailable = true
  }

  override fun resolveAsHuman(
    clientId: String,
    subject: String,
    tenantId: String,
    tokenExpiresAt: Instant?,
  ): EffectiveAccessTesterResult {
    val body =
      mockMvc
        .perform(
          get("/api/v1/access/context/me/$tenantId")
            .accept("application/json")
            .with(humanJwt(clientId, subject, tokenExpiresAt)),
        )
        .andExpect(status().isOk)
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
        .andReturn()
        .response
        .contentAsString
    return EffectiveAccessTesterResult(toDomain(objectMapper.readValue(body, AccessContextResponse::class.java)))
  }

  override fun resolveAsMachine(
    clientId: String,
    targetMembershipId: String,
    tenantId: String,
    scopes: List<String>,
  ): EffectiveAccessTesterResult {
    val body =
      mockMvc
        .perform(
          get("/api/v1/access/context/memberships/$targetMembershipId/$tenantId")
            .accept("application/json")
            .with(machineJwt(clientId, scopes)),
        )
        .andExpect(status().isOk)
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
        .andReturn()
        .response
        .contentAsString
    return EffectiveAccessTesterResult(toDomain(objectMapper.readValue(body, AccessContextResponse::class.java)))
  }

  override fun assertHumanCallFails(
    clientId: String,
    subject: String,
    tenantId: String,
    expected: IamErrorCode,
    tokenExpiresAt: Instant?,
  ) {
    val result =
      mockMvc
        .perform(
          get("/api/v1/access/context/me/$tenantId")
            .accept("application/json")
            .with(humanJwt(clientId, subject, tokenExpiresAt)),
        )
        .andExpect(statusMatcher(expected))
    if (expected == IamErrorCode.ACCESS_REVOKED) {
      result.andExpect(jsonPath("$.error.code").value(expected.name))
    } else {
      result.andExpect(jsonPath("$.code").value(expected.name))
    }
  }

  override fun assertMachineCallFails(
    clientId: String,
    targetMembershipId: String,
    tenantId: String,
    scopes: List<String>,
    expected: IamErrorCode,
  ) {
    mockMvc
      .perform(
        get("/api/v1/access/context/users/$targetMembershipId/$tenantId")
          .accept("application/json")
          .with(machineJwt(clientId, scopes)),
      )
      .andExpect(statusMatcher(expected))
      .andExpect(jsonPath("$.code").value(expected.name))
  }

  private fun statusMatcher(code: IamErrorCode) =
    when (code) {
      IamErrorCode.ACCESS_REVOKED -> status().isUnauthorized
      IamErrorCode.ACCESS_CONTEXT_UNAVAILABLE -> status().isServiceUnavailable
      else -> status().isForbidden
    }

  private fun humanJwt(clientId: String, subject: String, expiresAt: Instant?) =
    jwt().jwt { token ->
      token
        .subject(subject)
        .issuedAt(clock.instant().minusSeconds(5))
        .expiresAt(expiresAt ?: clock.instant().plusSeconds(3600))
        .claim(CognitoJwtClaims.TOKEN_USE, "access")
        .claim(CognitoJwtClaims.CLIENT_ID, clientId)
    }

  private fun machineJwt(clientId: String, scopes: List<String>) =
    jwt().jwt { token ->
      token
        .subject("machine-caller")
        .issuedAt(clock.instant().minusSeconds(5))
        .expiresAt(clock.instant().plusSeconds(3600))
        .claim(CognitoJwtClaims.TOKEN_USE, "access")
        .claim(CognitoJwtClaims.CLIENT_ID, clientId)
        .claim(CognitoJwtClaims.SCOPE, scopes.joinToString(" "))
    }

  private fun toDomain(dto: AccessContextResponse): AccessContext =
    AccessContext(
      productId = dto.productId,
      tenantId = dto.tenantId,
      membershipId = dto.membershipId,
      roles = dto.roles,
      effectivePermissions = dto.effectivePermissions,
      restrictedPermissions =
        dto.restrictedPermissions.map { item ->
          RestrictedPermission(
            permission = item.permission,
            reason =
              when (item.reason) {
                RestrictedPermissionResponse.Reason.SUBSCRIPTION_EXPIRED -> RestrictionReason.SUBSCRIPTION_EXPIRED
                RestrictedPermissionResponse.Reason.TRIAL_EXPIRED -> RestrictionReason.TRIAL_EXPIRED
                RestrictedPermissionResponse.Reason.OPTION_EXPIRED -> RestrictionReason.OPTION_EXPIRED
                RestrictedPermissionResponse.Reason.PLAN_REQUIRED -> RestrictionReason.PLAN_REQUIRED
                RestrictedPermissionResponse.Reason.OPTION_REQUIRED -> RestrictionReason.OPTION_REQUIRED
              },
            expiredAt = item.expiredAt?.toInstant(),
          )
        },
      validUntil = dto.validUntil.toInstant(),
    )
}
