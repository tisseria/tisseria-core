package com.tisseria.iam.lib.account

import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Clock
import java.time.Duration
import java.time.Instant

class GatewayIamAccountClient(
  gatewayBaseUrl: String,
  private val clock: Clock = Clock.systemUTC(),
  private val http: HttpClient =
    HttpClient.newBuilder()
      .connectTimeout(CONNECT_TIMEOUT)
      .followRedirects(HttpClient.Redirect.NEVER)
      .build(),
) : IamAccountClient {
  private val baseUrl = gatewayBaseUrl.trim().trimEnd('/')
  private val lock = Any()
  private var cached: CachedToken? = null

  init {
    require(baseUrl.startsWith("http://") || baseUrl.startsWith("https://")) {
      "tisseria.security.account.gateway-base-url must be an http(s) URL"
    }
  }

  override fun openAccount(account: OpenAccount): OpenedAccount {
    val token = machineToken()
    val response =
      post(
        path = PROVISIONING,
        body =
          AccountJson.obj(
            mapOf(
              "username" to account.username,
              "email" to account.email,
              "password" to account.password,
              "consumerReference" to account.consumerReference,
            ) + listOfNotNull(
              account.membershipUsername?.let { "membershipUsername" to it },
              account.firstName?.let { "firstName" to it },
              account.lastName?.let { "lastName" to it },
              account.phoneNumber?.let { "phoneNumber" to it },
            ).toMap(),
          ),
        bearer = token,
      )
    if (response.statusCode() !in 200..299) {
      throw IamAccountException(
        response.statusCode(),
        failure("Provisioning", response.statusCode(), response.body()),
      )
    }
    return OpenedAccount(
      tenantId = required(response.body(), "tenantId"),
      membershipId = required(response.body(), "membershipId"),
      role = required(response.body(), "role"),
      origin = required(response.body(), "origin"),
    )
  }

  private fun machineToken(): String {
    synchronized(lock) {
      val now = clock.instant()
      val current = cached
      if (current != null && now.isBefore(current.expiresAt)) {
        return current.value
      }
      val response = post(TOKEN, "{}", bearer = null)
      if (response.statusCode() !in 200..299) {
        throw IamAccountException(
          response.statusCode(),
          failure("Machine token", response.statusCode(), response.body()),
        )
      }
      val accessToken = required(response.body(), "accessToken")
      val expiresIn = AccountJson.number(response.body(), "expiresIn") ?: 0
      val lifetime = (expiresIn - EXPIRY_SKEW_SECONDS).coerceAtLeast(1).toLong()
      cached = CachedToken(accessToken, now.plusSeconds(lifetime))
      return accessToken
    }
  }

  private fun post(path: String, body: String, bearer: String?): HttpResponse<String> {
    val builder =
      HttpRequest.newBuilder(URI.create(baseUrl + path))
        .timeout(REQUEST_TIMEOUT)
        .header("Content-Type", "application/json")
        .header("Accept", "application/json")
        .POST(HttpRequest.BodyPublishers.ofString(body))
    if (bearer != null) {
      builder.header("Authorization", "Bearer $bearer")
    }
    return http.send(builder.build(), HttpResponse.BodyHandlers.ofString())
  }

  private fun required(json: String, key: String): String {
    val value = AccountJson.text(json, key)?.takeIf { it.isNotBlank() }
    return value ?: throw IamAccountException(200, "Account response has no $key")
  }

  private fun failure(call: String, status: Int, body: String): String {
    val code = AccountJson.text(body, "code")?.takeIf { it.isNotBlank() }
    return if (code == null) "$call failed with status $status" else "$call failed with status $status ($code)"
  }

  private data class CachedToken(
    val value: String,
    val expiresAt: Instant,
  )

  private companion object {
    const val TOKEN = "/auth/m2m/token"
    const val PROVISIONING = "/provisioning"
    const val EXPIRY_SKEW_SECONDS = 30
    val CONNECT_TIMEOUT: Duration = Duration.ofSeconds(5)
    val REQUEST_TIMEOUT: Duration = Duration.ofSeconds(10)
  }
}
