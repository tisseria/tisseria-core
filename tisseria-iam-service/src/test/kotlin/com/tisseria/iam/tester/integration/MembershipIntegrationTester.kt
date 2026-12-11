package com.tisseria.iam.tester.integration

import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.domain.model.MembershipOrigin
import com.tisseria.iam.domain.model.MembershipState
import com.tisseria.iam.domain.model.ProductPermissionCatalog
import com.tisseria.iam.domain.model.ProductIdentityMapping
import com.tisseria.iam.generated.model.MembershipListResponse
import com.tisseria.iam.generated.model.MembershipResponse
import com.tisseria.iam.infra.secondary.inmemory.InMemoryAccessInvalidationOutbox
import com.tisseria.iam.infra.secondary.inmemory.InMemoryEntitlementStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryMembershipStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryPermissionCatalogStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryProductIdentityMappingStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryRolePermissionStore
import com.tisseria.iam.infra.security.CognitoJwtClaims
import com.tisseria.iam.tester.MembershipTester
import com.tisseria.iam.testutil.fluent.MembershipListTesterResult
import com.tisseria.iam.testutil.fluent.MembershipTesterResult
import org.assertj.core.api.Assertions.assertThat
import org.springframework.http.MediaType
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt
import org.springframework.stereotype.Component
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import java.util.concurrent.ConcurrentHashMap
import tools.jackson.databind.ObjectMapper

@Component
class MembershipIntegrationTester(
  private val mockMvc: MockMvc,
  private val objectMapper: ObjectMapper,
  private val identities: InMemoryProductIdentityMappingStore,
  private val memberships: InMemoryMembershipStore,
  private val roles: InMemoryRolePermissionStore,
  private val catalogs: InMemoryPermissionCatalogStore,
  private val entitlements: InMemoryEntitlementStore,
  private val invalidations: InMemoryAccessInvalidationOutbox,
) : MembershipTester {

  private val membershipIdByExternal = ConcurrentHashMap<String, String>()

  override fun clear() {
    identities.clear()
    memberships.clear()
    roles.clear()
    catalogs.clear()
    entitlements.clear()
    invalidations.clear()
    membershipIdByExternal.clear()
  }

  override fun givenKnownRole(
    productId: String,
    role: String,
    permissions: Set<String>,
    principal: Boolean,
  ) {
    roles.put(productId, role, permissions, principal)
    catalogs.put(ProductPermissionCatalog(productId.trim().lowercase(), emptyMap()))
  }

  override fun givenIdentity(mapping: ProductIdentityMapping) {
    identities.register(mapping)
  }

  override fun create(
    clientId: String,
    subject: String,
    tenantId: String,
    userId: String,
    roles: Set<String>,
  ): MembershipTesterResult = readOne(postMembership(clientId, subject, tenantId, userId, roles))

  override fun list(clientId: String, subject: String, tenantId: String): MembershipListTesterResult {
    val body =
      mockMvc.perform(
        get("/api/v1/tenants/$tenantId/memberships")
          .accept(MediaType.APPLICATION_JSON)
          .with(humanJwt(clientId, subject)),
      )
        .andExpect(status().isOk)
        .andReturn()
        .response
        .contentAsString
    val response = objectMapper.readValue(body, MembershipListResponse::class.java)
    return MembershipListTesterResult(response.memberships.map(::toDomain))
  }

  override fun get(clientId: String, subject: String, tenantId: String, userId: String): MembershipTesterResult =
    readOne(
      mockMvc.perform(
        get("/api/v1/tenants/$tenantId/memberships/${membershipPathId(tenantId, userId)}")
          .accept(MediaType.APPLICATION_JSON)
          .with(humanJwt(clientId, subject)),
      ),
    )

  override fun suspend(clientId: String, subject: String, tenantId: String, userId: String): MembershipTesterResult =
    readOne(postAction(clientId, subject, tenantId, userId, "suspend"))

  override fun activate(clientId: String, subject: String, tenantId: String, userId: String): MembershipTesterResult =
    readOne(postAction(clientId, subject, tenantId, userId, "activate"))

  override fun remove(clientId: String, subject: String, tenantId: String, userId: String): MembershipTesterResult =
    readOne(postAction(clientId, subject, tenantId, userId, "remove"))

  override fun replaceRoles(
    clientId: String,
    subject: String,
    tenantId: String,
    userId: String,
    roles: Set<String>,
  ): MembershipTesterResult =
    readOne(
      mockMvc.perform(
        post("/api/v1/tenants/$tenantId/memberships/${membershipPathId(tenantId, userId)}/roles")
          .contentType(MediaType.APPLICATION_JSON)
          .accept(MediaType.APPLICATION_JSON)
          .content(rolesJson(roles))
          .with(humanJwt(clientId, subject)),
      ),
    )

  override fun assertCreateFails(
    clientId: String,
    subject: String,
    tenantId: String,
    userId: String,
    roles: Set<String>,
    expected: IamErrorCode,
  ) {
    postMembership(clientId, subject, tenantId, userId, roles)
      .andExpect(statusFor(expected))
      .andExpect(jsonPath("$.code").value(expected.name))
  }

  override fun assertSuspendFails(
    clientId: String,
    subject: String,
    tenantId: String,
    userId: String,
    expected: IamErrorCode,
  ) {
    postAction(clientId, subject, tenantId, userId, "suspend")
      .andExpect(statusFor(expected))
      .andExpect(jsonPath("$.code").value(expected.name))
  }

  override fun assertRemoveFails(
    clientId: String,
    subject: String,
    tenantId: String,
    userId: String,
    expected: IamErrorCode,
  ) {
    postAction(clientId, subject, tenantId, userId, "remove")
      .andExpect(statusFor(expected))
      .andExpect(jsonPath("$.code").value(expected.name))
  }

  override fun assertReplaceRolesFails(
    clientId: String,
    subject: String,
    tenantId: String,
    userId: String,
    roles: Set<String>,
    expected: IamErrorCode,
  ) {
    mockMvc.perform(
      post("/api/v1/tenants/$tenantId/memberships/$userId/roles")
        .contentType(MediaType.APPLICATION_JSON)
        .accept(MediaType.APPLICATION_JSON)
        .content(rolesJson(roles))
        .with(humanJwt(clientId, subject)),
    )
      .andExpect(statusFor(expected))
      .andExpect(jsonPath("$.code").value(expected.name))
  }

  override fun assertGetFails(
    clientId: String,
    subject: String,
    tenantId: String,
    userId: String,
    expected: IamErrorCode,
  ) {
    mockMvc.perform(
      get("/api/v1/tenants/$tenantId/memberships/${membershipPathId(tenantId, userId)}")
        .accept(MediaType.APPLICATION_JSON)
        .with(humanJwt(clientId, subject)),
    )
      .andExpect(statusFor(expected))
      .andExpect(jsonPath("$.code").value(expected.name))
  }

  override fun assertProjection(productId: String, tenantId: String, userId: String, active: Boolean) {
    val projection = memberships.findMembershipByExternalId(productId, tenantId, userId)
    assertThat(projection).isNotNull
    assertThat(projection!!.isFullyActive()).isEqualTo(active)
  }

  override fun assertInvalidations(productId: String, tenantId: String, userId: String, reasons: List<String>) {
    val membershipId = membershipPathId(tenantId, userId)
    assertThat(invalidations.recorded(productId, tenantId, membershipId).map { it.reason }).containsExactlyElementsOf(reasons)
  }

  override fun assertNoInvalidation(productId: String, tenantId: String, userId: String) {
    val membershipId = membershipPathId(tenantId, userId)
    assertThat(invalidations.recorded(productId, tenantId, membershipId)).isEmpty()
  }

  private fun postMembership(
    clientId: String,
    subject: String,
    tenantId: String,
    userId: String,
    roles: Set<String>,
  ) =
    mockMvc.perform(
      post("/api/v1/tenants/$tenantId/memberships")
        .contentType(MediaType.APPLICATION_JSON)
        .accept(MediaType.APPLICATION_JSON)
        .content("""{"externalId":"$userId","roles":[${roles.joinToString(",") { "\"$it\"" }}]}""")
        .with(humanJwt(clientId, subject)),
    )

  private fun postAction(clientId: String, subject: String, tenantId: String, userId: String, action: String) =
    mockMvc.perform(
      post("/api/v1/tenants/$tenantId/memberships/${membershipPathId(tenantId, userId)}/$action")
        .accept(MediaType.APPLICATION_JSON)
        .with(humanJwt(clientId, subject)),
    )

  private fun readOne(result: org.springframework.test.web.servlet.ResultActions): MembershipTesterResult {
    val body = result.andExpect(status().isOk).andReturn().response.contentAsString
    val dto = objectMapper.readValue(body, MembershipResponse::class.java)
    membershipIdByExternal["${dto.tenantId}:${dto.externalId}"] = dto.membershipId
    return MembershipTesterResult(toDomain(dto))
  }

  private fun membershipPathId(tenantId: String, externalId: String): String =
    membershipIdByExternal["$tenantId:$externalId"] ?: externalId

  private fun toDomain(dto: MembershipResponse): Membership =
    Membership(
      membershipId = dto.membershipId,
      productId = dto.productId,
      tenantId = dto.tenantId,
      externalId = dto.externalId,
      roles = dto.roles.toSet(),
      state = MembershipState.valueOf(dto.state.name),
      origin = MembershipOrigin.valueOf(dto.origin.name),
    )

  private fun rolesJson(roles: Set<String>): String =
    """{"roles":[${roles.joinToString(",") { "\"$it\"" }}]}"""

  private fun statusFor(code: IamErrorCode) =
    when (code) {
      IamErrorCode.MEMBERSHIP_NOT_FOUND, IamErrorCode.IDENTITY_NOT_FOUND -> status().isNotFound
      IamErrorCode.MEMBERSHIP_CONFLICT, IamErrorCode.LAST_OWNER_PROTECTED, IamErrorCode.UNKNOWN_ROLE -> status().isConflict
      IamErrorCode.INVALID_REQUEST -> status().isBadRequest
      else -> status().isForbidden
    }

  private fun humanJwt(clientId: String, subject: String) =
    jwt().jwt { token ->
      token.subject(subject)
        .claim(CognitoJwtClaims.TOKEN_USE, "access")
        .claim(CognitoJwtClaims.CLIENT_ID, clientId)
    }
}
