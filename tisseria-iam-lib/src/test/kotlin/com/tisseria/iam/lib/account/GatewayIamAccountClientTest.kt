package com.tisseria.iam.lib.account

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import com.tisseria.iam.lib.access.CurrentAccess
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import java.net.InetSocketAddress
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicInteger

class GatewayIamAccountClientTest {

  @Test
  fun `first opening fetches a machine token and the next one reuses it`() {
    val tokens = AtomicInteger()
    val openings = AtomicInteger()
    val server = server(
      onToken = {
        tokens.incrementAndGet()
        assertThat(it.requestMethod).isEqualTo("POST")
        assertThat(it.requestHeaders.getFirst("Authorization")).isNull()
        200 to """{"accessToken":"example-machine-token","tokenType":"Bearer","expiresIn":3600}"""
      },
      onOpen = {
        openings.incrementAndGet()
        assertThat(it.requestHeaders.getFirst("Authorization")).isEqualTo("Bearer example-machine-token")
        val body = it.requestBody.readBytes().decodeToString()
        assertThat(body).contains(""""password":"chosen-by-marie"""")
        assertThat(body).doesNotContain("productCode")
        200 to opened()
      },
    )
    server.start()
    try {
      val client = client(server)
      val opened = client.openAccount(marie())
      val again = client.openAccount(marie())
      assertThat(tokens.get()).isEqualTo(1)
      assertThat(openings.get()).isEqualTo(2)
      assertThat(opened).isEqualTo(again)
      assertThat(opened.tenantId).isEqualTo("tnt-marie")
      assertThat(marie().toString()).doesNotContain("chosen-by-marie")
    } finally {
      server.stop(0)
    }
  }

  @Test
  fun `an expired machine token is fetched again`() {
    val tokens = AtomicInteger()
    val clock = MutableClock(Instant.parse("2026-12-04T15:00:00Z"))
    val server = server(
      onToken = {
        val n = tokens.incrementAndGet()
        200 to """{"accessToken":"token-$n","tokenType":"Bearer","expiresIn":40}"""
      },
      onOpen = {
        val bearer = it.requestHeaders.getFirst("Authorization")
        it.requestBody.readBytes()
        200 to opened()
          .also { assertThat(bearer).startsWith("Bearer token-") }
      },
    )
    server.start()
    try {
      val client = client(server, clock)
      client.openAccount(marie())
      clock.instant = clock.instant.plusSeconds(11)
      client.openAccount(marie())
      assertThat(tokens.get()).isEqualTo(2)
    } finally {
      server.stop(0)
    }
  }

  @Test
  fun `a password quote is escaped and a failed opening keeps the token out of the error`() {
    val server = server(
      onToken = { 200 to """{"accessToken":"example-machine-token","tokenType":"Bearer","expiresIn":3600}""" },
      onOpen = {
        val body = it.requestBody.readBytes().decodeToString()
        assertThat(body).contains(""""password":"a\"b"""")
        403 to """{"code":"INSUFFICIENT_SCOPE","message":"Missing scope"}"""
      },
    )
    server.start()
    try {
      val client = client(server)
      assertThatThrownBy {
        client.openAccount(
          OpenAccount("marie@escalia.example", "marie@escalia.example", "a\"b", "signup-marie"),
        )
      }
        .isInstanceOf(IamAccountException::class.java)
        .hasMessage("Provisioning failed with status 403 (INSUFFICIENT_SCOPE)")
        .hasMessageNotContaining("a\"b")
        .hasMessageNotContaining("example-machine-token")
    } finally {
      server.stop(0)
    }
  }

  @Test
  fun `a refused machine token is not followed by provisioning`() {
    val openings = AtomicInteger()
    val server = server(
      onToken = { 403 to """{"code":"UNKNOWN_PRODUCT"}""" },
      onOpen = {
        openings.incrementAndGet()
        200 to opened()
      },
    )
    server.start()
    try {
      assertThatThrownBy { client(server).openAccount(marie()) }
        .isInstanceOf(IamAccountException::class.java)
        .hasMessage("Machine token failed with status 403 (UNKNOWN_PRODUCT)")
      assertThat(openings.get()).isZero()
    } finally {
      server.stop(0)
    }
  }

  @Test
  fun `collaborator creation sends the profile with the caller token`() {
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    server.createContext("/tenants/TFY-A-9G/collaborators") { exchange ->
      val body = exchange.requestBody.readBytes().decodeToString()
      assertThat(body).contains(""""username":"jean.martin"""")
      assertThat(body).contains(""""firstName":"Jean"""")
      assertThat(body).contains(""""lastName":"Martin"""")
      assertThat(body).contains(""""roles":["RRR"]""")
      assertThat(exchange.requestHeaders.getFirst("Authorization")).isEqualTo("Bearer internal-token")
      assertThat(exchange.requestHeaders.getFirst("X-Tisseria-Product")).isEqualTo("escalia")
      write(
        exchange,
        201,
        """{"membership":{"membershipId":"MJ3W-CCWY-Q21","username":"jean.martin","firstName":"Jean","lastName":"Martin"},"loginUsername":"jean.martin@example.com","identityCreated":true,"invitationSent":false,"temporaryPassword":"once"}""",
      )
    }
    server.start()
    try {
      val created =
        client(server).createCollaborator(
          access("Bearer internal-token", "TFY-A-9G"),
          NewCollaborator("jean.martin", "Jean", "Martin", "jean.martin@example.com", setOf("RRR")),
        )
      assertThat(created.membershipId).isEqualTo("MJ3W-CCWY-Q21")
      assertThat(created.username).isEqualTo("jean.martin")
      assertThat(created.firstName).isEqualTo("Jean")
      assertThat(created.lastName).isEqualTo("Martin")
      assertThat(created.loginUsername).isEqualTo("jean.martin@example.com")
      assertThat(created.identityCreated).isTrue()
      assertThat(created.temporaryPassword).isEqualTo("once")
      assertThat(created.toString()).doesNotContain("once")
    } finally {
      server.stop(0)
    }
  }

  @Test
  fun `a refused collaborator creation keeps the token out of the error`() {
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    server.createContext("/tenants/local/collaborators") { exchange ->
      exchange.requestBody.readBytes()
      write(exchange, 409, """{"code":"UNKNOWN_ROLE"}""")
    }
    server.start()
    try {
      assertThatThrownBy {
        client(server).createCollaborator(
          access("internal-token", "local"),
          NewCollaborator("jean.martin", "Jean", "Martin", "jean.martin@example.com", setOf("RRR")),
        )
      }
        .isInstanceOf(IamAccountException::class.java)
        .hasMessage("Collaborator creation failed with status 409 (UNKNOWN_ROLE)")
        .hasMessageNotContaining("internal-token")
    } finally {
      server.stop(0)
    }
  }

  @Test
  fun `the collaborator list drops platform grants and keeps seats created on the product`() {
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    server.createContext("/tenants/TFY/memberships") { exchange ->
      assertThat(exchange.requestMethod).isEqualTo("GET")
      assertThat(exchange.requestHeaders.getFirst("Authorization")).isEqualTo("Bearer human-token")
      assertThat(exchange.requestHeaders.getFirst("X-Tisseria-Product")).isEqualTo("escalia")
      write(
        exchange,
        200,
        """
        {"memberships":[
          {"membershipId":"m-owner","externalId":"sub-owner","roles":["OWNER"],"state":"ACTIVE","origin":"ACCOUNT_OPENING","firstName":"Marie","lastName":"Dupont"},
          {"membershipId":"m-staff","externalId":"sub-staff","roles":["RRR"],"state":"ACTIVE","origin":"GRANTED","firstName":"Jean","lastName":"Martin"},
          {"membershipId":"m-platform","externalId":"sub-platform","roles":["OWNER"],"state":"ACTIVE","origin":"PLATFORM_GRANT","firstName":"Back","lastName":"Office"}
        ]}
        """.trimIndent(),
      )
    }
    server.start()
    try {
      val listed = client(server).listCollaborators(access("human-token", "TFY"))
      assertThat(listed.map { it.membershipId }).containsExactly("m-owner", "m-staff")
      assertThat(listed.first { it.membershipId == "m-staff" }.roles).containsExactly("RRR")
      assertThat(listed.map { it.origin }).doesNotContain("PLATFORM_GRANT")
    } finally {
      server.stop(0)
    }
  }

  @Test
  fun `the gateway url must be http`() {
    assertThatThrownBy { GatewayIamAccountClient("escalia.api.tisseria.com") }
      .isInstanceOf(IllegalArgumentException::class.java)
  }

  private fun client(server: HttpServer, clock: Clock = Clock.systemUTC()): GatewayIamAccountClient {
    val port = server.address.port
    return GatewayIamAccountClient("http://127.0.0.1:$port", clock = clock)
  }

  @Test
  fun `a caller without tenant cannot reach IAM`() {
    assertThatThrownBy { GatewayIamAccountClient("http://127.0.0.1:1").listCollaborators(access("token", "")) }
      .isInstanceOf(IamAccountException::class.java)
      .hasMessage("Collaborator list requires a tenant id")
  }

  private fun access(token: String, tenant: String) =
    CurrentAccess(productId = "escalia", tenantId = tenant, membershipId = "m-owner", subject = "sub-owner", accessToken = token)

  private fun marie() = OpenAccount("marie@escalia.example", "marie@escalia.example", "chosen-by-marie", "signup-marie")

  private fun opened() =
    """{"tenantId":"tnt-marie","membershipId":"mbr-marie","role":"OWNER","origin":"ACCOUNT_OPENING"}"""

  private fun server(
    onToken: (HttpExchange) -> Pair<Int, String>,
    onOpen: (HttpExchange) -> Pair<Int, String>,
  ): HttpServer {
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    server.createContext("/auth/m2m/token") { exchange ->
      val (status, body) = onToken(exchange)
      write(exchange, status, body)
    }
    server.createContext("/provisioning") { exchange ->
      val (status, body) = onOpen(exchange)
      write(exchange, status, body)
    }
    return server
  }

  private fun write(exchange: HttpExchange, status: Int, body: String) {
    exchange.requestBody.readBytes()
    val bytes = body.toByteArray()
    exchange.responseHeaders.add("Content-Type", "application/json")
    exchange.sendResponseHeaders(status, bytes.size.toLong())
    exchange.responseBody.use { it.write(bytes) }
  }

  private class MutableClock(var instant: Instant) : Clock() {
    override fun getZone(): ZoneId = ZoneId.of("UTC")

    override fun withZone(zone: ZoneId): Clock = this

    override fun instant(): Instant = instant
  }
}
