package com.tisseria.iam.suite

import com.mongodb.client.MongoClient
import com.tisseria.iam.IamApplication
import com.tisseria.iam.config.AuthenticationFixtureConfiguration
import com.tisseria.iam.domain.model.AccessContextInvalidated
import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.domain.model.MembershipOrigin
import com.tisseria.iam.domain.model.MembershipState
import com.tisseria.iam.domain.model.ProductIdentityMapping
import com.tisseria.iam.domain.model.ProductPermissionCatalog
import com.tisseria.iam.domain.model.ProductRole
import com.tisseria.iam.domain.model.RolePermission
import com.tisseria.iam.domain.spi.MembershipUnitOfWorkSpi
import com.tisseria.iam.domain.spi.RoleRepositorySpi
import com.tisseria.iam.infra.secondary.inmemory.InMemoryAccessInvalidationOutbox
import com.tisseria.iam.infra.secondary.inmemory.InMemoryMembershipStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryPermissionCatalogStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryProductIdentityMappingStore
import com.tisseria.iam.infra.secondary.inmemory.InMemoryRolePermissionStore
import com.tisseria.iam.infra.secondary.mongo.MongoAccessInvalidationOutbox
import com.tisseria.iam.infra.secondary.mongo.MongoMembershipRepository
import com.tisseria.iam.infra.security.CognitoJwtClaims
import com.tisseria.iam.testutil.MembershipPermissionFixtures
import java.time.Duration
import java.time.Instant
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.bson.Document
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.testcontainers.containers.GenericContainer
import org.testcontainers.utility.DockerImageName

@TestConfiguration
@Import(AuthenticationFixtureConfiguration::class)
class MembershipOutboxCompanions {
  @Bean
  fun inMemoryMembershipStore(): InMemoryMembershipStore = InMemoryMembershipStore()

  @Bean
  fun inMemoryRolePermissionStore(): InMemoryRolePermissionStore = InMemoryRolePermissionStore()

  @Bean
  fun inMemoryAccessInvalidationOutbox(): InMemoryAccessInvalidationOutbox = InMemoryAccessInvalidationOutbox()
}

@SpringBootTest(classes = [IamApplication::class, MembershipOutboxCompanions::class])
@AutoConfigureMockMvc
class MembershipOutboxUseCaseIT(
  @Autowired private val mockMvc: MockMvc,
  @Autowired private val identities: InMemoryProductIdentityMappingStore,
  @Autowired private val roles: RoleRepositorySpi,
  @Autowired private val catalogs: InMemoryPermissionCatalogStore,
  @Autowired private val memberships: MongoMembershipRepository,
  @Autowired private val outbox: MongoAccessInvalidationOutbox,
  @Autowired private val unitOfWork: MembershipUnitOfWorkSpi,
  @Autowired private val mongo: MongoClient,
) {
  @Test
  fun `a suspension writes the membership and the outbox envelope in one transaction`() {
    seed()
    create("sub-ada", "sub-ada")
    create("sub-ben", "sub-ada")
    val adaMembershipId = memberships.findByExternalId("escalia", TENANT, "sub-ada")!!.membershipId

    mockMvc.perform(
      post("/api/v1/tenants/$TENANT/memberships/$adaMembershipId/suspend")
        .accept(MediaType.APPLICATION_JSON)
        .with(humanJwt("sub-ben")),
    ).andExpect(status().isOk)

    assertThat(memberships.findByExternalId("escalia", TENANT, "sub-ada")!!.state).isEqualTo(MembershipState.SUSPENDED)
    val documents = outboxDocuments()
    assertThat(documents).hasSize(1)
    val document = documents.single()
    assertThat(document.getString("eventType")).isEqualTo(AccessContextInvalidated.EVENT_TYPE)
    assertThat(document.getString("productId")).isEqualTo("escalia")
    assertThat(document.get("publishedAt")).isNull()
    val payload = document.getString("payload")
    assertThat(payload).contains("\"eventType\":\"AccessContextInvalidated\"")
    assertThat(payload).contains("\"reason\":\"MEMBERSHIP_SUSPENDED\"")
    assertThat(payload).contains("\"membershipId\":\"$adaMembershipId\"")
    assertThat(payload).contains("\"invalidationId\":\"${document.getString("_id")}\"")
    assertThat(payload).doesNotContain("roles")
  }

  @Test
  fun `a failed write keeps neither the membership nor the invalidation`() {
    val membership =
      Membership(
        membershipId = "mbr-rollback",
        productId = "escalia",
        tenantId = TENANT,
        externalId = "sub-rollback",
        roles = setOf("OWNER"),
        state = MembershipState.ACTIVE,
        origin = MembershipOrigin.GRANTED,
      )
    assertThatThrownBy {
      unitOfWork.write<Unit> {
        memberships.save(membership)
        outbox.append(
          AccessContextInvalidated(
            invalidationId = "inv-rollback",
            productId = "escalia",
            tenantId = TENANT,
            membershipId = "mbr-rollback",
            occurredAt = Instant.parse("2026-12-04T12:00:00Z"),
            reason = AccessContextInvalidated.MEMBERSHIP_REMOVED,
          ),
        )
        throw IllegalStateException("stop before commit")
      }
    }.isInstanceOf(IllegalStateException::class.java)

    assertThat(memberships.findByExternalId("escalia", TENANT, "sub-rollback")).isNull()
    assertThat(outboxDocuments().map { it.getString("_id") }).doesNotContain("inv-rollback")
  }

  private fun outboxDocuments(): List<Document> =
    mongo.getDatabase("tisseria-iam")
      .getCollection(MongoAccessInvalidationOutbox.COLLECTION)
      .find()
      .into(mutableListOf())

  private fun seed() {
    identities.register(ProductIdentityMapping("escalia", "sub-ada", "mbr-ada"))
    identities.register(ProductIdentityMapping("escalia", "sub-ben", "mbr-ben"))
    roles.save(
      ProductRole(
        productId = "escalia",
        code = "OWNER",
        name = "OWNER",
        description = "",
        permissions = MembershipPermissionFixtures.ALL.map { RolePermission(code = it) },
        catalogVersion = "",
        principal = true,
      ),
    )
    catalogs.put(ProductPermissionCatalog("escalia", emptyMap()))
  }

  private fun create(externalId: String, callerSubject: String) {
    mockMvc.perform(
      post("/api/v1/tenants/$TENANT/memberships")
        .contentType(MediaType.APPLICATION_JSON)
        .accept(MediaType.APPLICATION_JSON)
        .content("""{"externalId":"$externalId","roles":["OWNER"]}""")
        .with(humanJwt(callerSubject)),
    ).andExpect(status().isOk)
  }

  private fun humanJwt(subject: String) =
    jwt().jwt { token ->
      token.subject(subject)
        .claim(CognitoJwtClaims.TOKEN_USE, "access")
        .claim(CognitoJwtClaims.CLIENT_ID, "escalia-human-client-01")
    }

  companion object {
    private const val TENANT = "tenant-north"

    private val mongo =
      GenericContainer(DockerImageName.parse("mongo:7.0"))
        .withExposedPorts(27017)
        .withCommand("--replSet", "rs0", "--bind_ip_all")

    init {
      mongo.start()
      val initiated =
        mongo.execInContainer(
          "mongosh",
          "--quiet",
          "--eval",
          "rs.initiate({_id:'rs0',members:[{_id:0,host:'localhost:27017'}]})",
        )
      check(initiated.exitCode == 0) { initiated.stderr + initiated.stdout }
      val deadline = System.nanoTime() + Duration.ofSeconds(20).toNanos()
      var primary = false
      while (!primary && System.nanoTime() < deadline) {
        val hello = mongo.execInContainer("mongosh", "--quiet", "--eval", "db.hello().isWritablePrimary")
        primary = hello.stdout.contains("true")
        if (!primary) Thread.sleep(500)
      }
      check(primary) { "Mongo replica set did not elect a primary" }
    }

    @DynamicPropertySource
    @JvmStatic
    fun register(registry: DynamicPropertyRegistry) {
      val host = mongo.host
      val port = mongo.getMappedPort(27017)
      registry.add("tisseria.iam.mongodb.uri") { "mongodb://$host:$port/?directConnection=true" }
      registry.add("tisseria.iam.mongodb.database") { "tisseria-iam" }
    }
  }
}
