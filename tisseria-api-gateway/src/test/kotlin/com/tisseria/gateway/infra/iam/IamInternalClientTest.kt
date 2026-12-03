package com.tisseria.gateway.infra.iam

import com.tisseria.gateway.config.GatewayProperties
import com.tisseria.gateway.infra.registry.CallerType
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.web.client.RestClient

class IamInternalClientTest {

  private lateinit var server: MockWebServer
  private lateinit var tokenServer: MockWebServer
  private lateinit var client: IamInternalClient

  @BeforeEach
  fun setUp() {
    server = MockWebServer()
    tokenServer = MockWebServer()
    server.start()
    tokenServer.start()
    val properties =
      GatewayProperties(
        services = GatewayProperties.Services(iam = server.url("/").toString().trimEnd('/')),
        machineAuth =
          GatewayProperties.MachineAuth(
            tokenUri = tokenServer.url("/oauth2/token").toString(),
            clientId = "gateway-machine",
            clientSecret = "secret",
            scope = "tisseria-iam/gateway-internal",
          ),
      )
    val tokenProvider = MachineAccessTokenProvider(RestClient.builder(), properties)
    client = IamInternalClient(RestClient.builder(), properties, tokenProvider)
  }

  @AfterEach
  fun tearDown() {
    server.shutdown()
    tokenServer.shutdown()
  }

  @Test
  fun `listRegisteredClients loads registry from iam`() {
    tokenServer.enqueue(
      MockResponse()
        .setResponseCode(200)
        .setHeader("Content-Type", "application/json")
        .setBody("""{"access_token":"tok-1","expires_in":3600,"token_type":"Bearer"}"""),
    )
    server.enqueue(
      MockResponse()
        .setResponseCode(200)
        .setHeader("Content-Type", "application/json")
        .setBody(
          """
          {
            "clients": [
              {"clientId":"hum-1","productId":"tisseria","callerType":"H2M"},
              {"clientId":"mac-1","productId":"escalia","callerType":"M2M"}
            ]
          }
          """.trimIndent(),
        ),
    )

    val clients = client.listRegisteredClients()

    assertThat(clients).hasSize(2)
    assertThat(clients[0].productId).isEqualTo("tisseria")
    assertThat(clients[0].callerType).isEqualTo(CallerType.H2M)
    assertThat(tokenServer.takeRequest().body.readUtf8()).contains("client_credentials")
    val iamRequest = server.takeRequest()
    assertThat(iamRequest.getHeader("Authorization")).isEqualTo("Bearer tok-1")
    assertThat(iamRequest.path).isEqualTo("/internal/v1/clients")
  }
}