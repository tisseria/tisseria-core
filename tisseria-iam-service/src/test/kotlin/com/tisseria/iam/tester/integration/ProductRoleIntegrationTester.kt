package com.tisseria.iam.tester.integration

import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.model.CatalogPermission
import com.tisseria.iam.domain.model.CatalogSnapshot
import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.domain.model.MembershipOrigin
import com.tisseria.iam.domain.model.MembershipState
import com.tisseria.iam.domain.model.ProductIdentityMapping
import com.tisseria.iam.domain.model.ProductPermissionCatalog
import com.tisseria.iam.generated.model.ProductRoleResponse
import com.tisseria.iam.domain.model.ProductRole
import com.tisseria.iam.domain.model.RolePermission
import com.tisseria.iam.infra.secondary.inmemory.InMemoryAccessInvalidationOutbox
import com.tisseria.iam.infra.secondary.inmemory.InMemoryCatalogSnapshotStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryMembershipStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryPermissionCatalogStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryProductIdentityMappingStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryRolePermissionStore
import com.tisseria.iam.infra.security.CognitoJwtClaims
import com.tisseria.iam.testutil.MembershipPermissionFixtures
import com.tisseria.securitycatalog.permissions.TisseriaPermissions
import com.tisseria.iam.tester.ProductRoleTester
import com.tisseria.iam.testutil.fluent.ProductRoleTesterResult
import org.assertj.core.api.Assertions.assertThat
import org.springframework.http.MediaType
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt
import org.springframework.stereotype.Component
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import tools.jackson.databind.ObjectMapper

@Component
class ProductRoleIntegrationTester(
  private val mockMvc: MockMvc,
  private val objectMapper: ObjectMapper,
  private val identities: InMemoryProductIdentityMappingStore,
  private val memberships: InMemoryMembershipStore,
  private val roles: InMemoryRolePermissionStore,
  private val snapshots: InMemoryCatalogSnapshotStore,
  private val catalogs: InMemoryPermissionCatalogStore,
  private val invalidations: InMemoryAccessInvalidationOutbox,
) : ProductRoleTester {
  override fun clear() {
    identities.clear()
    memberships.clear()
    roles.clear()
    snapshots.clear()
    catalogs.clear()
    invalidations.clear()
  }

  override fun givenIdentity(subject: String, userId: String) {
    identities.register(ProductIdentityMapping("escalia", subject, userId))
  }

  override fun givenCatalog(version: String, permissions: Map<String, String?>) {
    snapshots.put(
      CatalogSnapshot(
        productId = "escalia",
        version = version,
        permissions = permissions.map { (code, feature) -> CatalogPermission(code, feature) },
      ),
    )
  }

  override fun givenGovernor() {
    roles.put(
      "escalia",
      "OWNER",
      MembershipPermissionFixtures.ALL + setOf(TisseriaPermissions.ROLES_READ, TisseriaPermissions.ROLES_CREATE, TisseriaPermissions.ROLES_EDIT),
      principal = true,
    )
    catalogs.put(ProductPermissionCatalog("escalia", emptyMap()))
    givenHolder("tenant-north", "sub-ada", setOf("OWNER"))
  }

  override fun givenHolder(tenantId: String, userId: String, roleCodes: Set<String>, active: Boolean) {
    val externalId = if (userId == "user-ada") "sub-ada" else userId
    memberships.save(
      Membership(
        membershipId = "mbr-$tenantId-$externalId",
        productId = "escalia",
        tenantId = tenantId,
        externalId = externalId,
        roles = roleCodes,
        state = if (active) MembershipState.ACTIVE else MembershipState.SUSPENDED,
        origin = MembershipOrigin.GRANTED,
        securityIdentifiers = setOf(externalId),
      ),
    )
  }

  override fun create(code: String, name: String, permissions: List<String>, description: String): ProductRoleTesterResult =
    toResult(post(code, name, permissions, description).andExpect(status().isOk).andReturn().response.contentAsString)

  override fun replace(code: String, name: String, permissions: List<String>, description: String): ProductRoleTesterResult =
    toResult(
      mockMvc.perform(
        put("/api/v1/tenants/tenant-north/roles/$code")
          .contentType(MediaType.APPLICATION_JSON)
          .content(body(name, permissions, description))
          .with(humanJwt()),
      ).andExpect(status().isOk).andReturn().response.contentAsString,
    )

  override fun read(code: String): ProductRoleTesterResult =
    toResult(
      mockMvc.perform(
        get("/api/v1/tenants/tenant-north/roles/$code")
          .accept(MediaType.APPLICATION_JSON)
          .with(humanJwt()),
      ).andExpect(status().isOk).andReturn().response.contentAsString,
    )

  override fun assertCreateFails(code: String, name: String, permissions: List<String>, error: IamErrorCode) {
    post(code, name, permissions, "").andExpect(statusFor(error)).andExpect(jsonPath("$.code").value(error.name))
  }

  override fun assertReplaceFails(code: String, name: String, permissions: List<String>, error: IamErrorCode) {
    mockMvc.perform(
      put("/api/v1/tenants/tenant-north/roles/$code")
        .contentType(MediaType.APPLICATION_JSON)
        .content(body(name, permissions, ""))
        .with(humanJwt()),
    ).andExpect(statusFor(error)).andExpect(jsonPath("$.code").value(error.name))
  }

  override fun assertInvalidated(tenantId: String, userId: String) {
    val membershipId = memberships.findByExternalId("escalia", tenantId, if (userId == "user-ada") "sub-ada" else userId)!!.membershipId
    assertThat(invalidations.recorded("escalia", tenantId, membershipId).map { it.reason })
      .containsExactly("ROLE_DEFINITION_CHANGED")
  }

  override fun assertNotInvalidated(tenantId: String, userId: String) {
    val membershipId = memberships.findByExternalId("escalia", tenantId, if (userId == "user-ada") "sub-ada" else userId)!!.membershipId
    assertThat(invalidations.recorded("escalia", tenantId, membershipId)).isEmpty()
  }

  override fun assertHolderStillHas(tenantId: String, userId: String, roleCode: String) {
    val externalId = if (userId == "user-ada") "sub-ada" else userId
    assertThat(memberships.findByExternalId("escalia", tenantId, externalId)!!.roles).contains(roleCode)
  }

  override fun assertRestricted(permission: String) {
    mockMvc.perform(
      get("/api/v1/access/context/me/tenant-north")
        .accept(MediaType.APPLICATION_JSON)
        .with(humanJwt()),
    ).andExpect(status().isOk)
      .andExpect(jsonPath("$.restrictedPermissions[?(@.permission == '$permission')].permission").value(permission))
      .andExpect(jsonPath("$.effectivePermissions[?(@ == '$permission')]").isEmpty)
  }

  private fun post(code: String, name: String, permissions: List<String>, description: String) =
    mockMvc.perform(
      post("/api/v1/tenants/tenant-north/roles")
        .contentType(MediaType.APPLICATION_JSON)
        .content(body(name, permissions, description, code))
        .with(humanJwt()),
    )

  private fun body(name: String, permissions: List<String>, description: String, code: String? = null): String {
    val codes = permissions.joinToString(",") { "\"$it\"" }
    val codeField = if (code == null) "" else """"code":"$code","""
    return """{$codeField"name":"$name","description":"$description","permissions":[$codes]}"""
  }

  private fun toResult(json: String): ProductRoleTesterResult {
    val dto = objectMapper.readValue(json, ProductRoleResponse::class.java)
    return ProductRoleTesterResult(
      ProductRole(
        productId = "escalia",
        code = dto.code,
        name = dto.name,
        description = dto.description,
        catalogVersion = dto.catalogVersion,
        permissions =
          dto.permissions.map { permission ->
            RolePermission(code = permission.code, commercialFeature = permission.commercialFeature, copiedFromCatalog = true)
          },
        principal = false,
      ),
    )
  }

  private fun statusFor(error: IamErrorCode) =
    when (error) {
      IamErrorCode.UNKNOWN_PERMISSION, IamErrorCode.ROLE_CONFLICT -> status().isConflict
      IamErrorCode.ROLE_NOT_FOUND -> status().isNotFound
      IamErrorCode.CATALOG_UNAVAILABLE -> status().isServiceUnavailable
      else -> status().isBadRequest
    }

  private fun humanJwt() =
    jwt().jwt { token ->
      token.subject("sub-ada")
        .claim(CognitoJwtClaims.TOKEN_USE, "access")
        .claim(CognitoJwtClaims.CLIENT_ID, "escalia-human-client-01")
    }
}
