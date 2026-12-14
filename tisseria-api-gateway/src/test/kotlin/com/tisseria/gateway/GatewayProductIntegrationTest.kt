package com.tisseria.gateway

import com.github.benmanes.caffeine.cache.Caffeine
import com.tisseria.gateway.config.GatewayProperties
import com.tisseria.gateway.infra.access.SeatContext
import com.tisseria.gateway.infra.access.SeatContextLoader
import com.tisseria.gateway.infra.host.TrustedHostProductResolver
import com.tisseria.gateway.infra.iam.HostSeatProbe
import com.tisseria.gateway.infra.iam.IamInternalClient
import com.tisseria.gateway.infra.jwt.ExchangeOutcome
import com.tisseria.gateway.infra.jwt.InternalAccessTokenExchangeService
import com.tisseria.gateway.infra.registry.CachedIdentityResolver
import com.tisseria.gateway.infra.registry.CallerType
import com.tisseria.gateway.infra.registry.ClientRegistryHolder
import com.tisseria.gateway.infra.registry.RegisteredClient
import com.tisseria.gateway.infra.registry.ResolvedIdentity
import com.nimbusds.jose.jwk.JWKSet
import com.nimbusds.jose.jwk.RSAKey
import com.nimbusds.jose.jwk.source.ImmutableJWKSet
import com.nimbusds.jose.proc.SecurityContext
import com.tisseria.iam.lib.jwt.InternalAccessTokenMintRequest
import com.tisseria.iam.lib.jwt.TisseriaInternalJwtEncoder
import jakarta.servlet.DispatcherType
import jakarta.servlet.RequestDispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.ObjectProvider
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator
import org.springframework.security.oauth2.jwt.JwtClaimsSet
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.oauth2.jwt.JwtEncoderParameters
import org.springframework.security.oauth2.jwt.JwtValidators
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder
import java.security.interfaces.RSAPublicKey
import java.time.Instant
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.beans.factory.annotation.Autowired
import java.security.KeyPairGenerator
import java.util.concurrent.TimeUnit

@SpringBootTest(
  webEnvironment = SpringBootTest.WebEnvironment.MOCK,
  properties = [
    "tisseria.gateway.revocation.enabled=false",
    "tisseria.gateway.machine-auth.token-uri=",
    "tisseria.gateway.machine-auth.client-id=",
    "tisseria.gateway.machine-auth.client-secret=",
    "tisseria.gateway.host-routing.base-domain=api.tisseria.com",
    "tisseria.gateway.host-routing.default-product-id=tisseria",
  ],
)
@AutoConfigureMockMvc
class GatewayProductIntegrationTest {

  @Autowired private lateinit var mockMvc: MockMvc
  @Autowired private lateinit var clientRegistryHolder: ClientRegistryHolder

  @Test
  fun `registry not loaded is unavailable but unknown clients are forbidden after loading`() {
    val registry = ClientRegistryHolder()
    val exchange =
      InternalAccessTokenExchangeService(
        cognitoDecoder,
        signingEncoder,
        registry,
        hostResolver,
        iamClient,
        HostSeatProbe { _, _, _ -> false },
        noSeat,
        identityResolver,
        gatewayProperties,
      )
    val authorization = "Bearer ${testToken()}"
    registry.markRefreshFailed("IAM unavailable")
    assertThat(exchange.exchange(authorization, "api.tisseria.com"))
      .isEqualTo(ExchangeOutcome.failure(503, "IAM client registry unavailable"))

    registry.replace(emptyList())
    assertThat(exchange.exchange(authorization, "api.tisseria.com"))
      .isEqualTo(ExchangeOutcome.failure(403, "Token does not match host product"))

    registry.replace(listOf(RegisteredClient("client-1", "tisseria", CallerType.H2M)))
    registry.markRefreshFailed("IAM unavailable")
    assertThat(exchange.exchange(authorization, "api.tisseria.com"))
      .isInstanceOf(ExchangeOutcome.Success::class.java)

    registry.replace(listOf(RegisteredClient("client-1", "tisseria", CallerType.M2M)))
    assertThat(exchange.exchange(authorization, "api.tisseria.com", requestPath = "/api/ping"))
      .isEqualTo(ExchangeOutcome.failure(403, "Machine tokens cannot access product APIs"))
  }

  @Test
  fun `an internal human token on tenants is forwarded unchanged`() {
    val registry = ClientRegistryHolder()
    val exchange =
      InternalAccessTokenExchangeService(
        cognitoDecoder,
        signingEncoder,
        registry,
        hostResolver,
        iamClient,
        HostSeatProbe { _, _, _ -> false },
        noSeat,
        identityResolver,
        gatewayProperties,
      )
    val token = testToken()
    val outcome = exchange.exchange("Bearer $token", "api.tisseria.com", requestPath = "/tenants/local/collaborators")
    assertThat(outcome).isInstanceOf(ExchangeOutcome.Success::class.java)
    val success = outcome as ExchangeOutcome.Success
    assertThat(success.token.accessToken).isEqualTo(token)
    assertThat(success.token.subject).isEqualTo("subject-1")
    assertThat(success.token.productId).isEqualTo("tisseria")

    assertThat(exchange.exchange("Bearer $token", "escalia.api.tisseria.com", requestPath = "/tenants/local/collaborators"))
      .isEqualTo(ExchangeOutcome.failure(403, "Token does not match host product"))
  }

  @Test
  fun `a tisseria human token is accepted on the escalia host when that client has an active seat`() {
    val registry = ClientRegistryHolder()
    registry.replace(listOf(RegisteredClient("client-1", "tisseria", CallerType.H2M)))
    val exchange =
      InternalAccessTokenExchangeService(
        cognitoDecoder,
        signingEncoder,
        registry,
        hostResolver,
        iamClient,
        HostSeatProbe { _, product, tenant -> product == "escalia" && tenant == "TFY-A-9G" },
        seatOn("escalia", "TFY-A-9G"),
        identityResolver,
        gatewayProperties,
      )
    val outcome =
      exchange.exchange(
        "Bearer ${testToken()}",
        "escalia.api.tisseria.com",
        requestPath = "/api/v1/tenants/TFY-A-9G/collaborators",
      )
    assertThat(outcome).isInstanceOf(ExchangeOutcome.Success::class.java)
    assertThat((outcome as ExchangeOutcome.Success).token.productId).isEqualTo("escalia")
    assertThat(outcome.token.tenantId).isEqualTo("TFY-A-9G")

    assertThat(
      exchange.exchange(
        "Bearer ${testToken()}",
        "escalia.api.tisseria.com",
        requestPath = "/api/v1/tenants/other/collaborators",
      ),
    ).isEqualTo(ExchangeOutcome.failure(403, "Token does not match host product"))
  }

  @Test
  fun `an escalia human token is accepted on the tisseria host when that client has an active seat`() {
    val registry = ClientRegistryHolder()
    registry.replace(listOf(RegisteredClient("client-1", "escalia", CallerType.H2M)))
    val cognito = cognitoAccessToken()
    val exchange =
      InternalAccessTokenExchangeService(
        cognito.decoder,
        signingEncoder,
        registry,
        hostResolver,
        iamClient,
        HostSeatProbe { _, product, tenant -> product == "escalia" && tenant == "TFY-A-9G" },
        seatOn("escalia", "TFY-A-9G"),
        identityResolver,
        gatewayProperties,
      )
    val outcome =
      exchange.exchange(
        "Bearer ${cognito.token}",
        "api.tisseria.com",
        requestPath = "/tenants/TFY-A-9G/collaborators",
        productHeader = "escalia",
      )
    assertThat(outcome).isInstanceOf(ExchangeOutcome.Success::class.java)
    assertThat((outcome as ExchangeOutcome.Success).token.productId).isEqualTo("escalia")

    assertThat(
      exchange.exchange(
        "Bearer ${cognito.token}",
        "api.tisseria.com",
        requestPath = "/tenants/other/collaborators",
        productHeader = "escalia",
      ),
    ).isEqualTo(ExchangeOutcome.failure(403, "Token does not match host product"))
  }

  @Test
  fun `the tenant header is verified against the seat and signed in the internal token`() {
    val exchange = apiExchange(seatOn("tisseria", "TXD-N-3Z"))

    val outcome = exchange.exchange("Bearer ${testToken()}", "api.tisseria.com", "TXD-N-3Z", "/api/v1/collaborators")

    assertThat(outcome).isInstanceOf(ExchangeOutcome.Success::class.java)
    val token = (outcome as ExchangeOutcome.Success).token
    assertThat(token.tenantId).isEqualTo("TXD-N-3Z")
    assertThat(token.membershipId).isEqualTo("mem-TXD-N-3Z")
    assertThat(token.accessContext).contains("TXD-N-3Z")
    val signed = encoder.decode(token.accessToken)!!
    assertThat(signed.getClaimAsString("tenant_id")).isEqualTo("TXD-N-3Z")
    assertThat(signed.getClaimAsString("user_id")).isEqualTo("mem-TXD-N-3Z")
  }

  @Test
  fun `a named tenant without a seat is refused`() {
    val exchange = apiExchange(seatOn("tisseria", "TXD-N-3Z"))

    assertThat(exchange.exchange("Bearer ${testToken()}", "api.tisseria.com", "other", "/api/v1/collaborators"))
      .isEqualTo(ExchangeOutcome.failure(403, "No active seat on this tenant"))
    assertThat(exchange.exchange("Bearer ${testToken()}", "api.tisseria.com", null, "/api/v1/tenants/other/leases"))
      .isEqualTo(ExchangeOutcome.failure(403, "No active seat on this tenant"))
  }

  @Test
  fun `a tenant header that contradicts the path is refused`() {
    val exchange = apiExchange(seatOn("tisseria", "TXD-N-3Z"))

    assertThat(exchange.exchange("Bearer ${testToken()}", "api.tisseria.com", "other", "/api/v1/tenants/TXD-N-3Z/leases"))
      .isEqualTo(ExchangeOutcome.failure(403, "Tenant header does not match path"))
  }

  @Test
  fun `without a named tenant the single seat is used`() {
    val cache = Caffeine.newBuilder().build<String, ResolvedIdentity>()
    cache.put("tisseria:subject-1", ResolvedIdentity("tisseria", "subject-1", "mem-TXD-N-3Z", "TXD-N-3Z"))
    val exchange = apiExchange(seatOn("tisseria", "TXD-N-3Z"), CachedIdentityResolver(cache, iamClient))

    val outcome = exchange.exchange("Bearer ${testToken()}", "api.tisseria.com", null, "/api/v1/collaborators")

    assertThat((outcome as ExchangeOutcome.Success).token.tenantId).isEqualTo("TXD-N-3Z")
    assertThat(encoder.decode(outcome.token.accessToken)!!.getClaimAsString("tenant_id")).isEqualTo("TXD-N-3Z")
  }

  @Test
  fun `without a named tenant or a single seat no tenant is signed`() {
    val exchange = apiExchange(seatOn("tisseria", "TXD-N-3Z"))

    val outcome = exchange.exchange("Bearer ${testToken()}", "api.tisseria.com", null, "/api/v1/collaborators")

    assertThat((outcome as ExchangeOutcome.Success).token.tenantId).isNull()
    assertThat(outcome.token.accessContext).isNull()
    assertThat(encoder.decode(outcome.token.accessToken)!!.getClaimAsString("tenant_id")).isNull()
  }

  @Test
  fun `a refused exchange answers with a json reason`() {
    drainIam()
    accessContexts.clear()
    iamServer.enqueue(json(404, """{"code":"MEMBERSHIP_NOT_FOUND"}"""))

    val body =
      mockMvc.perform(
        post("/api/ping")
          .header("Host", "api.tisseria.com")
          .header("Authorization", "Bearer ${testToken()}")
          .header("X-Tisseria-Tenant-Id", "tenant-south")
          .contentType("application/json")
          .content("{}"),
      ).andExpect(status().isForbidden).andReturn().response.contentAsString

    assertThat(body).isEqualTo("""{"code":"ACCESS_DENIED","message":"No active seat on this tenant"}""")
    assertThat(iamServer.takeRequest().path).isEqualTo("/api/v1/access/context/me/tenant-south")
  }

  private fun apiExchange(
    seats: SeatContextLoader,
    resolver: CachedIdentityResolver = identityResolver,
  ): InternalAccessTokenExchangeService {
    val registry = ClientRegistryHolder()
    registry.replace(listOf(RegisteredClient("client-1", "tisseria", CallerType.H2M)))
    return InternalAccessTokenExchangeService(
      cognitoDecoder,
      signingEncoder,
      registry,
      hostResolver,
      iamClient,
      HostSeatProbe { _, _, _ -> false },
      seats,
      resolver,
      gatewayProperties,
    )
  }

  private val noSeat = SeatContextLoader { _, _, _, _ -> null }

  private fun seatOn(productId: String, tenantId: String) =
    SeatContextLoader { _, product, _, tenant ->
      if (product == productId && tenant == tenantId) {
        SeatContext(tenant, "mem-$tenant", """{"productId":"$product","tenantId":"$tenant","membershipId":"mem-$tenant"}""")
      } else {
        null
      }
    }

  @Autowired private lateinit var cognitoDecoder: JwtDecoder
  @Autowired private lateinit var signingEncoder: ObjectProvider<TisseriaInternalJwtEncoder>
  @Autowired private lateinit var hostResolver: TrustedHostProductResolver
  @Autowired private lateinit var iamClient: IamInternalClient
  @Autowired private lateinit var identityResolver: CachedIdentityResolver
  @Autowired private lateinit var gatewayProperties: GatewayProperties

  @BeforeEach
  fun seedRegistry() {
    clientRegistryHolder.replace(
      listOf(RegisteredClient("client-1", "tisseria", CallerType.H2M)),
    )
  }

  @Test
  fun `public JWKS exposes the signing public key`() {
    mockMvc.perform(get("/.well-known/jwks.json"))
      .andExpect(status().isOk)
      .andExpect(content().json(encoder.publicJwkSetJson()))
  }

  @Test
  fun `error dispatch preserves unauthorized and direct error requests are denied`() {
    mockMvc.perform(
      get("/error")
        .requestAttr(RequestDispatcher.ERROR_STATUS_CODE, 401)
        .with { request -> request.apply { dispatcherType = DispatcherType.ERROR } },
    ).andExpect(status().isUnauthorized)

    mockMvc.perform(get("/error")).andExpect(status().isForbidden)
  }

  @Test
  fun `valid token is exchanged and forwarded to real product endpoint`() {
    productServer.enqueue(
      MockResponse()
        .setResponseCode(200)
        .setHeader("Content-Type", "application/json")
        .setBody("""{"backend":"tisseria","authenticated":true}"""),
    )

    val token = testToken()

    val result =
      mockMvc
        .perform(
          post("/api/ping")
            .header("Host", "api.tisseria.com")
            .header("Authorization", "Bearer $token")
            .contentType("application/json")
            .content("{}"),
        )
        .andExpect(status().isOk)
        .andReturn()

    assertThat(result.response.contentAsString).contains("\"backend\":\"tisseria\"")
    val forwarded = productServer.takeRequest()
    assertThat(forwarded.getHeader("Authorization")).startsWith("Bearer ")
  }

  private fun cognitoAccessToken(): CognitoAccessToken {
    val generator = KeyPairGenerator.getInstance("RSA")
    generator.initialize(2048)
    val keyPair = generator.generateKeyPair()
    val publicKey = keyPair.public as RSAPublicKey
    val jwk = RSAKey.Builder(publicKey).privateKey(keyPair.private).keyID("cognito-test").build()
    val now = Instant.now()
    val token =
      NimbusJwtEncoder(ImmutableJWKSet<SecurityContext>(JWKSet(jwk)))
        .encode(
          JwtEncoderParameters.from(
            JwtClaimsSet.builder()
              .issuer("https://cognito.example")
              .subject("subject-1")
              .issuedAt(now)
              .expiresAt(now.plusSeconds(600))
              .claim("client_id", "client-1")
              .claim("token_use", "access")
              .build(),
          ),
        )
        .tokenValue
    return CognitoAccessToken(token, NimbusJwtDecoder.withPublicKey(publicKey).build())
  }

  private data class CognitoAccessToken(val token: String, val decoder: JwtDecoder)

  private fun testToken(): String = encoder.mint(
    InternalAccessTokenMintRequest(
      subject = "subject-1",
      productId = "tisseria",
      clientId = "client-1",
      callerType = "H2M",
    ),
  )

  companion object {
    private val productServer = MockWebServer().apply { start() }
    private val iamServer = MockWebServer().apply { start() }
    private val encoder = createEncoder()

    @JvmStatic
    @AfterAll
    fun stop() {
      productServer.shutdown()
      iamServer.shutdown()
    }

    @JvmStatic
    @DynamicPropertySource
    fun properties(registry: DynamicPropertyRegistry) {
      registry.add("tisseria.gateway.services.products.tisseria") {
        productServer.url("/").toString().trimEnd('/')
      }
      registry.add("tisseria.gateway.services.iam") {
        iamServer.url("/").toString().trimEnd('/')
      }
    }

    private fun createEncoder(): TisseriaInternalJwtEncoder {
      val generator = KeyPairGenerator.getInstance("RSA")
      generator.initialize(2048)
      val keyPair = generator.generateKeyPair()
      val pem =
        "-----BEGIN PRIVATE KEY-----\n" +
          java.util.Base64.getEncoder().encodeToString(keyPair.private.encoded).chunked(64).joinToString("\n") +
          "\n-----END PRIVATE KEY-----"
      return TisseriaInternalJwtEncoder.create(
        issuer = "https://identity.test",
        signingPrivateKeyPem = pem,
        accessTtlSeconds = 600,
        keyId = "test-key",
      )
    }
  }

  @Autowired private lateinit var accessContexts: com.tisseria.gateway.infra.access.AccessContextCache
  @Autowired private lateinit var invalidation: com.tisseria.gateway.infra.access.AccessContextInvalidationHandler

  @Test
  fun `signup returns the human token and context and reuses the machine token`() {
    drainIam()
    val human = testToken()
    repeat(2) {
      if (it == 0) {
        iamServer.enqueue(json(200, """{"accessToken":"machine-token-secret","tokenType":"Bearer","expiresIn":3600}"""))
      }
      iamServer.enqueue(json(200, """{"tenantId":"tenant-north","membershipId":"mem-1","role":"OWNER","origin":"ACCOUNT_OPENING"}"""))
      iamServer.enqueue(json(200, """{"status":"AUTHENTICATED","accessToken":"$human","tokenType":"Bearer","expiresIn":900}"""))
      if (it == 0) {
        iamServer.enqueue(json(200, contextJson("escalia")))
      }
    }

    val before = iamServer.requestCount
    val first = signup()
    val second = signup()

    assertThat(first).contains(""""accessToken":"$human"""")
    assertThat(first).contains(""""tenantId":"tenant-north"""")
    assertThat(first).contains("catalog-read")
    assertThat(first).doesNotContain("machine-token-secret")
    assertThat(first).doesNotContain("signup-secret")
    assertThat(second).contains("catalog-read")

    val paths = (0 until (iamServer.requestCount - before)).map { iamServer.takeRequest().path }
    assertThat(paths).containsExactly(
      "/api/v1/auth/m2m/token",
      "/api/v1/provisioning",
      "/api/v1/auth/login",
      "/api/v1/access/context/me/tenant-north",
      "/api/v1/provisioning",
      "/api/v1/auth/login",
    )
  }

  @Test
  fun `login returns the access context for the tenant header`() {
    drainIam()
    val human = testToken()
    iamServer.enqueue(json(200, """{"status":"AUTHENTICATED","accessToken":"$human","tokenType":"Bearer","expiresIn":900}"""))
    iamServer.enqueue(json(200, contextJson("tisseria")))

    val body =
      mockMvc.perform(
        post("/auth/login")
          .header("Host", "api.tisseria.com")
          .header("X-Tisseria-Tenant-Id", "tenant-north")
          .contentType("application/json")
          .content("""{"username":"marie@escalia.example","password":"login-secret"}"""),
      ).andExpect(status().isOk).andReturn().response.contentAsString

    assertThat(body).contains("catalog-read")
    assertThat(body).doesNotContain("login-secret")
    val login = iamServer.takeRequest()
    assertThat(login.path).isEqualTo("/api/v1/auth/login")
    assertThat(login.body.readUtf8()).contains(""""productCode":"tisseria"""")
    assertThat(iamServer.takeRequest().path).isEqualTo("/api/v1/access/context/me/tenant-north")
  }

  @Test
  fun `login hides spring 500 payload from the client`() {
    drainIam()
    iamServer.enqueue(
      json(
        500,
        """{"timestamp":"2026-12-13T01:20:55.698Z","status":500,"error":"Internal Server Error","path":"/api/v1/auth/login"}""",
      ),
    )

    val body =
      mockMvc
        .perform(
          post("/auth/login")
            .header("Host", "api.tisseria.com")
            .contentType("application/json")
            .content("""{"username":"marie@escalia.example","password":"login-secret"}"""),
        )
        .andExpect(status().isInternalServerError)
        .andReturn()
        .response
        .contentAsString

    assertThat(body).contains("UNEXPECTED_ERROR")
    assertThat(body).contains("ERR-001")
    assertThat(body).doesNotContain("timestamp")
    assertThat(body).doesNotContain("Internal Server Error")
    assertThat(body).doesNotContain("/api/v1/auth/login")
    assertThat(body).doesNotContain("login-secret")
  }

  @Test
  fun `provisioning keeps the machine bearer`() {
    drainIam()
    iamServer.enqueue(json(200, """{"tenantId":"tenant-north"}"""))

    mockMvc.perform(
      post("/provisioning")
        .header("Host", "escalia.api.tisseria.com")
        .header("Authorization", "Bearer machine-secret")
        .contentType("application/json")
        .content("""{"username":"marie@escalia.example","email":"marie@escalia.example","password":"x","consumerReference":"ref"}"""),
    ).andExpect(status().isOk)

    val forwarded = iamServer.takeRequest()
    assertThat(forwarded.path).isEqualTo("/api/v1/provisioning")
    assertThat(forwarded.getHeader("Authorization")).isEqualTo("Bearer machine-secret")
  }

  @Test
  fun `api call carries the cached context and an invalidation drops it`() {
    drainIam()
    accessContexts.clear()
    iamServer.enqueue(json(200, contextJson("tisseria")))
    productServer.enqueue(json(200, """{"ok":true}"""))
    productServer.enqueue(json(200, """{"ok":true}"""))

    val token = testToken()
    val first = apiPing(token)
    assertThat(first.getHeader(com.tisseria.gateway.infra.access.AccessContextLoader.HEADER)).contains("catalog-read")
    assertThat(iamServer.takeRequest().path).isEqualTo("/api/v1/access/context/me/tenant-north")

    invalidation.onMessage(
      """{"eventType":"AccessContextInvalidated","invalidationId":"inv-1","productId":"tisseria","tenantId":"tenant-north","membershipId":"mem-1","occurredAt":"2026-12-11T00:00:00Z","reason":"ROLE_DEFINITION_CHANGED","contractVersion":1}""",
    )
    assertThat(accessContexts.find("tisseria", "tenant-north", "subject-1")).isNull()

    iamServer.enqueue(json(200, contextJson("tisseria")))
    val second = apiPing(token)
    assertThat(second.getHeader(com.tisseria.gateway.infra.access.AccessContextLoader.HEADER)).contains("catalog-read")
    assertThat(iamServer.takeRequest().path).isEqualTo("/api/v1/access/context/me/tenant-north")
  }

  private fun drainIam() {
    while (iamServer.takeRequest(1, TimeUnit.MILLISECONDS) != null) {
      // Drop responses left by another test.
    }
  }

  private fun signup(): String =
    mockMvc.perform(
      post("/signup")
        .header("Host", "escalia.api.tisseria.com")
        .contentType("application/json")
        .content(
          """{"username":"marie@escalia.example","email":"marie@escalia.example","password":"signup-secret","consumerReference":"signup-marie"}""",
        ),
    ).andExpect(status().isOk).andReturn().response.contentAsString

  private fun apiPing(token: String) =
    mockMvc.perform(
      post("/api/ping")
        .header("Host", "api.tisseria.com")
        .header("Authorization", "Bearer $token")
        .header("X-Tisseria-Tenant-Id", "tenant-north")
        .contentType("application/json")
        .content("{}"),
    ).andExpect(status().isOk).andReturn().let { productServer.takeRequest() }

  private fun contextJson(productId: String) =
    """{"productId":"$productId","tenantId":"tenant-north","membershipId":"mem-1","roles":["OWNER"],"effectivePermissions":["catalog-read"],"restrictedPermissions":[],"validUntil":"2099-01-01T00:00:00Z"}"""

  private fun json(status: Int, body: String) =
    MockResponse().setResponseCode(status).setHeader("Content-Type", "application/json").setBody(body)

  @TestConfiguration
  class JwtTestConfiguration {
    @Bean
    fun internalJwtEncoder(): TisseriaInternalJwtEncoder = encoder

    @Bean
    @Primary
    fun cognitoDecoder(): JwtDecoder {
      val jwk =
        com.nimbusds.jose.jwk.JWKSet.parse(encoder.publicJwkSetJson()).keys.first()
          as com.nimbusds.jose.jwk.RSAKey
      val decoder = NimbusJwtDecoder.withPublicKey(jwk.toRSAPublicKey()).build()
      decoder.setJwtValidator(
        DelegatingOAuth2TokenValidator(
          JwtValidators.createDefaultWithIssuer("https://identity.test"),
          JwtValidators.createDefault(),
        ),
      )
      return decoder
    }
  }
}
