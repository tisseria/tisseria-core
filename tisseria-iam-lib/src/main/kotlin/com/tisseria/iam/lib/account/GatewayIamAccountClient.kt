package com.tisseria.iam.lib.account

import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder
import org.springframework.boot.http.client.HttpClientSettings
import org.springframework.boot.http.client.HttpRedirects
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.web.client.RestClient
import java.time.Clock
import java.time.Duration
import java.time.Instant

class GatewayIamAccountClient(
  gatewayBaseUrl: String,
  restClientBuilder: RestClient.Builder = RestClient.builder(),
  private val clock: Clock = Clock.systemUTC(),
) : IamAccountClient {
  private val baseUrl = gatewayBaseUrl.trim().trimEnd('/')
  private val lock = Any()
  private var cached: CachedToken? = null
  private val iam: RestClient

  init {
    require(baseUrl.startsWith("http://") || baseUrl.startsWith("https://")) {
      "tisseria.security.account.gateway-base-url must be an http(s) URL"
    }
    iam =
      restClientBuilder
        .clone()
        .baseUrl(baseUrl)
        .requestFactory(
          ClientHttpRequestFactoryBuilder.detect().build(
            HttpClientSettings.defaults()
              .withTimeouts(CONNECT_TIMEOUT, REQUEST_TIMEOUT)
              .withRedirects(HttpRedirects.DONT_FOLLOW),
          ),
        )
        .build()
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
    if (response.statusCode !in 200..299) {
      throw IamAccountException(
        response.statusCode,
        failure("Provisioning", response.statusCode, response.body),
      )
    }
    return OpenedAccount(
      tenantId = required(response.body, "tenantId"),
      membershipId = required(response.body, "membershipId"),
      role = required(response.body, "role"),
      origin = required(response.body, "origin"),
    )
  }

  override fun createCollaborator(
    accessToken: String,
    tenantId: String,
    collaborator: NewCollaborator,
    productCode: String?,
  ): CreatedCollaborator {
    val bearer = accessToken.trim().removePrefix("Bearer ").trim()
    if (bearer.isEmpty()) {
      throw IamAccountException(401, "Collaborator creation requires an access token")
    }
    val tenant = tenantId.trim()
    if (tenant.isEmpty() || tenant.contains('/')) {
      throw IamAccountException(400, "Collaborator creation requires a tenant id")
    }
    val response =
      post(
        path = "/tenants/$tenant/collaborators",
        body = collaboratorBody(collaborator),
        bearer = bearer,
        product = productCode?.trim()?.takeIf { it.isNotEmpty() },
      )
    if (response.statusCode !in 200..299) {
      throw IamAccountException(
        response.statusCode,
        failure("Collaborator creation", response.statusCode, response.body),
      )
    }
    return CreatedCollaborator(
      membershipId = required(response.body, "membershipId"),
      username = required(response.body, "username"),
      firstName = required(response.body, "firstName"),
      lastName = required(response.body, "lastName"),
      loginUsername = required(response.body, "loginUsername"),
      identityCreated = AccountJson.flag(response.body, "identityCreated") == true,
      invitationSent = AccountJson.flag(response.body, "invitationSent") == true,
      temporaryPassword = AccountJson.text(response.body, "temporaryPassword")?.takeIf { it.isNotBlank() },
    )
  }

  override fun listCollaborators(
    accessToken: String,
    tenantId: String,
    productCode: String?,
  ): List<CollaboratorSeat> {
    val bearer = accessToken.trim().removePrefix("Bearer ").trim()
    if (bearer.isEmpty()) {
      throw IamAccountException(401, "Collaborator list requires an access token")
    }
    val tenant = tenantId.trim()
    if (tenant.isEmpty() || tenant.contains('/')) {
      throw IamAccountException(400, "Collaborator list requires a tenant id")
    }
    val response =
      get(
        path = "/tenants/$tenant/memberships",
        bearer = bearer,
        product = productCode?.trim()?.takeIf { it.isNotEmpty() },
      )
    if (response.statusCode !in 200..299) {
      throw IamAccountException(
        response.statusCode,
        failure("Collaborator list", response.statusCode, response.body),
      )
    }
    return AccountJson.objects(response.body, "memberships")
      .map { seat ->
        CollaboratorSeat(
          membershipId = required(seat, "membershipId"),
          externalId = AccountJson.text(seat, "externalId").orEmpty(),
          roles = AccountJson.stringArray(seat, "roles").orEmpty(),
          state = AccountJson.text(seat, "state").orEmpty(),
          origin = AccountJson.text(seat, "origin").orEmpty(),
          username = AccountJson.text(seat, "username"),
          firstName = AccountJson.text(seat, "firstName"),
          lastName = AccountJson.text(seat, "lastName"),
          email = AccountJson.text(seat, "email"),
        )
      }
      .filter { it.origin != PLATFORM_GRANT }
  }

  private fun collaboratorBody(collaborator: NewCollaborator): String {
    val fields =
      buildMap {
        put("username", collaborator.username)
        put("firstName", collaborator.firstName)
        put("lastName", collaborator.lastName)
        put("email", collaborator.email)
        collaborator.phoneNumber?.trim()?.takeIf { it.isNotEmpty() }?.let { put("phoneNumber", it) }
      }
    return AccountJson.obj(fields, mapOf("roles" to collaborator.roles.toList()))
  }

  private fun machineToken(): String {
    synchronized(lock) {
      val now = clock.instant()
      val current = cached
      if (current != null && now.isBefore(current.expiresAt)) {
        return current.value
      }
      val response = post(TOKEN, "{}", bearer = null)
      if (response.statusCode !in 200..299) {
        throw IamAccountException(
          response.statusCode,
          failure("Machine token", response.statusCode, response.body),
        )
      }
      val accessToken = required(response.body, "accessToken")
      val expiresIn = AccountJson.number(response.body, "expiresIn") ?: 0
      val lifetime = (expiresIn - EXPIRY_SKEW_SECONDS).coerceAtLeast(1).toLong()
      cached = CachedToken(accessToken, now.plusSeconds(lifetime))
      return accessToken
    }
  }

  private fun get(path: String, bearer: String, product: String?): CallResult {
    val request =
      iam.get()
        .uri(path)
        .accept(MediaType.APPLICATION_JSON)
        .header(HttpHeaders.AUTHORIZATION, "Bearer $bearer")
    if (product != null) {
      request.header(PRODUCT, product)
    }
    val entity =
      request
        .retrieve()
        .onStatus({ true }) { _, _ -> }
        .toEntity(String::class.java)
    return CallResult(entity.statusCode.value(), entity.body.orEmpty())
  }

  private fun post(path: String, body: String, bearer: String?, product: String? = null): CallResult {
    val request =
      iam.post()
        .uri(path)
        .contentType(MediaType.APPLICATION_JSON)
        .accept(MediaType.APPLICATION_JSON)
    if (bearer != null) {
      request.header(HttpHeaders.AUTHORIZATION, "Bearer $bearer")
    }
    if (product != null) {
      request.header(PRODUCT, product)
    }
    val entity =
      request
        .body(body)
        .retrieve()
        .onStatus({ true }) { _, _ -> }
        .toEntity(String::class.java)
    return CallResult(entity.statusCode.value(), entity.body.orEmpty())
  }

  private fun required(json: String, key: String): String {
    val value = AccountJson.text(json, key)?.takeIf { it.isNotBlank() }
    return value ?: throw IamAccountException(200, "Account response has no $key")
  }

  private fun failure(call: String, status: Int, body: String): String {
    val code = AccountJson.text(body, "code")?.takeIf { it.isNotBlank() }
    return if (code == null) "$call failed with status $status" else "$call failed with status $status ($code)"
  }

  private data class CallResult(
    val statusCode: Int,
    val body: String,
  )

  private data class CachedToken(
    val value: String,
    val expiresAt: Instant,
  )

  private companion object {
    const val TOKEN = "/auth/m2m/token"
    const val PROVISIONING = "/provisioning"
    const val PRODUCT = "X-Tisseria-Product"
    const val PLATFORM_GRANT = "PLATFORM_GRANT"
    const val EXPIRY_SKEW_SECONDS = 30
    val CONNECT_TIMEOUT: Duration = Duration.ofSeconds(5)
    val REQUEST_TIMEOUT: Duration = Duration.ofSeconds(10)
  }
}
