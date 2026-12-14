package com.tisseria.gateway.infra.iam

import com.tisseria.gateway.config.GatewayProperties
import org.springframework.http.MediaType
import org.springframework.http.client.SimpleClientHttpRequestFactory
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import tools.jackson.databind.JsonNode
import tools.jackson.databind.ObjectMapper
import java.time.Duration

@Component
class IamPublicClient(
  restClientBuilder: RestClient.Builder,
  properties: GatewayProperties,
  private val objectMapper: ObjectMapper,
) {
  private val iam: RestClient =
    restClientBuilder
      .baseUrl(properties.services.iam.trimEnd('/'))
      .requestFactory(
        SimpleClientHttpRequestFactory().apply {
          setConnectTimeout(Duration.ofSeconds(2))
          setReadTimeout(Duration.ofSeconds(20))
        },
      )
      .build()

  fun machineToken(productId: String): MachineToken {
    val response =
      post(
        path = "/api/v1/auth/m2m/token",
        body = """{"productCode":"$productId"}""",
        bearer = null,
      )
    if (response.status !in 200..299) {
      throw IamCallException(response.status, response.body)
    }
    val node = objectMapper.readTree(response.body)
    val accessToken = node.text("accessToken")
    val expiresIn = node.path("expiresIn").asInt(0)
    if (accessToken.isEmpty() || expiresIn <= 0) {
      throw IamCallException(502, """{"code":"MACHINE_TOKEN_INVALID"}""")
    }
    return MachineToken(accessToken, expiresIn)
  }

  fun post(path: String, body: String, bearer: String?): IamHttpResult = exchange("POST", path, body, bearer)

  fun get(path: String, bearer: String, productId: String? = null): IamHttpResult =
    exchange("GET", path, null, bearer, productId)

  private fun exchange(
    method: String,
    path: String,
    body: String?,
    bearer: String?,
    productId: String? = null,
  ): IamHttpResult {
    val spec =
      when (method) {
        "POST" ->
          iam.post().uri(path).contentType(MediaType.APPLICATION_JSON).body(body ?: "{}")
        else -> iam.get().uri(path)
      }
    if (bearer != null) {
      spec.header("Authorization", "Bearer $bearer")
    }
    productId?.trim()?.takeIf { it.isNotEmpty() }?.let { spec.header("X-Tisseria-Product", it) }
    return spec.exchange { _, response ->
      IamHttpResult(
        status = response.statusCode.value(),
        body = response.bodyTo(String::class.java).orEmpty(),
      )
    }
  }

  private fun JsonNode.text(name: String): String = path(name).asString("").trim()
}

data class MachineToken(
  val accessToken: String,
  val expiresIn: Int,
)

data class IamHttpResult(
  val status: Int,
  val body: String,
)

class IamCallException(
  val status: Int,
  val responseBody: String,
) : RuntimeException("IAM call failed with status $status")
