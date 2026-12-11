package com.tisseria.gateway

import com.tisseria.gateway.config.GatewayProperties
import com.tisseria.gateway.infra.host.TrustedHostProductResolver
import com.tisseria.gateway.infra.iam.IamInternalClient
import com.tisseria.gateway.infra.jwt.ExchangeOutcome
import com.tisseria.gateway.infra.jwt.InternalAccessTokenExchangeService
import com.tisseria.gateway.infra.registry.CachedIdentityResolver
import com.tisseria.gateway.infra.registry.CallerType
import com.tisseria.gateway.infra.registry.ClientRegistryHolder
import com.tisseria.gateway.infra.registry.RegisteredClient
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
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.oauth2.jwt.JwtValidators
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.beans.factory.annotation.Autowired
import java.security.KeyPairGenerator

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
    private val encoder = createEncoder()

    @JvmStatic
    @AfterAll
    fun stop() {
      productServer.shutdown()
    }

    @JvmStatic
    @DynamicPropertySource
    fun properties(registry: DynamicPropertyRegistry) {
      registry.add("tisseria.gateway.services.products.tisseria") {
        productServer.url("/").toString().trimEnd('/')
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
