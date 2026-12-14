package com.tisseria.iam.infra.secondary.catalog

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import com.tisseria.iam.domain.model.CatalogPermission
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.web.client.RestClient
import tools.jackson.databind.json.JsonMapper
import java.net.InetSocketAddress

class HttpCatalogSnapshotTest {

  @Test
  fun `a published catalog is read and an unknown product is absent`() {
    val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
    server.createContext("/api/v1/products/escalia/permissions") { exchange ->
      write(
        exchange,
        200,
        """{"catalogVersion":"3","permissions":[{"code":"leases-read","commercialFeature":"leases"}]}""",
      )
    }
    server.createContext("/api/v1/products/missing/permissions") { exchange ->
      write(exchange, 404, """{"code":"NOT_FOUND"}""")
    }
    server.start()
    try {
      val snapshot =
        HttpCatalogSnapshot(
          RestClient.builder().baseUrl("http://127.0.0.1:${server.address.port}").build(),
          JsonMapper.builder().build(),
        )
      val found = snapshot.find("Escalia")
      assertThat(found).isNotNull
      assertThat(found!!.productId).isEqualTo("escalia")
      assertThat(found.version).isEqualTo("3")
      assertThat(found.permissions).containsExactly(CatalogPermission("leases-read", "leases"))
      assertThat(snapshot.find("missing")).isNull()
    } finally {
      server.stop(0)
    }
  }

  private fun write(exchange: HttpExchange, status: Int, body: String) {
    exchange.requestBody.readBytes()
    val bytes = body.toByteArray()
    exchange.responseHeaders.add("Content-Type", "application/json")
    exchange.sendResponseHeaders(status, bytes.size.toLong())
    exchange.responseBody.use { it.write(bytes) }
  }
}
