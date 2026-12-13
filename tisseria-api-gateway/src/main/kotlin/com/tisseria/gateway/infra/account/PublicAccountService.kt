package com.tisseria.gateway.infra.account

import com.tisseria.gateway.infra.access.AccessContextLoader
import com.tisseria.gateway.infra.host.TrustedHostProductResolver
import com.tisseria.gateway.infra.iam.IamCallException
import com.tisseria.gateway.infra.iam.IamPublicClient
import com.tisseria.gateway.infra.iam.ProductMachineTokenCache
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.stereotype.Service
import tools.jackson.databind.ObjectMapper
import tools.jackson.databind.node.ObjectNode

@Service
class PublicAccountService(
  private val hosts: TrustedHostProductResolver,
  private val machineTokens: ProductMachineTokenCache,
  private val iam: IamPublicClient,
  private val contexts: AccessContextLoader,
  private val humanTokens: JwtDecoder,
  private val objectMapper: ObjectMapper,
) {
  fun signup(host: String?, body: ByteArray): AccountOutcome {
    val productId = hosts.resolve(host) ?: return AccountOutcome(404, """{"code":"UNKNOWN_HOST"}""")
    val request = objectNode(body) ?: return AccountOutcome(400, """{"code":"INVALID_JSON"}""")
    val username = request.text("username")
    val email = request.text("email")
    val password = request.text("password")
    val consumerReference = request.text("consumerReference")
    if (username.isEmpty() || email.isEmpty() || password.isEmpty() || consumerReference.isEmpty()) {
      return AccountOutcome(400, """{"code":"INVALID_SIGNUP"}""")
    }
    val machine =
      try {
        machineTokens.token(productId)
      } catch (ex: IamCallException) {
        return UnexpectedClientError.outcome(ex.status, ex.responseBody)
      }
    val provision =
      iam.post(
        path = "/api/v1/provisioning",
        body = provisioningBody(request),
        bearer = machine,
      )
    if (provision.status !in 200..299) {
      return UnexpectedClientError.outcome(provision.status, provision.body)
    }
    val opened = objectNode(provision.body.toByteArray()) ?: return AccountOutcome(502, """{"code":"INVALID_PROVISIONING"}""")
    val login =
      iam.post(
        path = "/api/v1/auth/login",
        body =
          objectMapper.writeValueAsString(
            mapOf(
              "username" to username,
              "password" to password,
              "productCode" to productId,
            ),
          ),
        bearer = null,
      )
    if (login.status !in 200..299) {
      return UnexpectedClientError.outcome(login.status, login.body)
    }
    val response = objectNode(login.body.toByteArray()) ?: return AccountOutcome(502, """{"code":"INVALID_LOGIN"}""")
    copyAccount(opened, response)
    if (response.text("status") != AUTHENTICATED) {
      return AccountOutcome(200, objectMapper.writeValueAsString(response))
    }
    val tenantId = response.text("tenantId")
    val accessToken = response.text("accessToken")
    val context = contexts.load(accessToken, productId, subjectOf(accessToken), tenantId)
      ?: return AccountOutcome(502, """{"code":"ACCESS_CONTEXT_UNAVAILABLE"}""")
    response.set("context", objectMapper.readTree(context))
    return AccountOutcome(200, objectMapper.writeValueAsString(response))
  }

  fun login(host: String?, requestPath: String, body: ByteArray, tenantId: String?): AccountOutcome {
    val productId = hosts.resolve(host) ?: return AccountOutcome(404, """{"code":"UNKNOWN_HOST"}""")
    val iamPath = iamLoginPath(requestPath) ?: return AccountOutcome(404, """{"code":"UNKNOWN_LOGIN"}""")
    val request = objectNode(body) ?: return AccountOutcome(400, """{"code":"INVALID_JSON"}""")
    request.put("productCode", productId)
    val login = iam.post(iamPath, objectMapper.writeValueAsString(request), bearer = null)
    if (login.status !in 200..299) {
      return UnexpectedClientError.outcome(login.status, login.body)
    }
    val response = objectNode(login.body.toByteArray()) ?: return AccountOutcome(login.status, login.body)
    val tenant = tenantId?.trim().orEmpty()
    if (response.text("status") != AUTHENTICATED || tenant.isEmpty()) {
      return AccountOutcome(200, objectMapper.writeValueAsString(response))
    }
    val accessToken = response.text("accessToken")
    val context = contexts.load(accessToken, productId, subjectOf(accessToken), tenant) ?: return AccountOutcome(200, objectMapper.writeValueAsString(response))
    response.set("context", objectMapper.readTree(context))
    return AccountOutcome(200, objectMapper.writeValueAsString(response))
  }

  private fun provisioningBody(request: ObjectNode): String {
    val body = objectMapper.createObjectNode()
    listOf(
      "username",
      "email",
      "password",
      "consumerReference",
      "membershipUsername",
      "firstName",
      "lastName",
      "phoneNumber",
    ).forEach { name ->
      val value = request.text(name)
      if (value.isNotEmpty()) {
        body.put(name, value)
      }
    }
    return objectMapper.writeValueAsString(body)
  }

  private fun copyAccount(opened: ObjectNode, response: ObjectNode) {
    listOf("tenantId", "membershipId", "role", "origin").forEach { name ->
      val value = opened.text(name)
      if (value.isNotEmpty()) {
        response.put(name, value)
      }
    }
  }

  private fun objectNode(body: ByteArray): ObjectNode? =
    runCatching { objectMapper.readTree(body) as? ObjectNode }.getOrNull()

  private fun ObjectNode.text(name: String): String = path(name).asString("").trim()

  private fun subjectOf(accessToken: String): String =
    try {
      humanTokens.decode(accessToken).subject?.trim().orEmpty()
    } catch (_: Exception) {
      ""
    }

  companion object {
    const val AUTHENTICATED: String = "AUTHENTICATED"
    private val challenge = Regex("^/auth/login/challenges/([^/]+)/respond$")

    fun iamLoginPath(requestPath: String): String? =
      when (requestPath) {
        "/auth/login" -> "/api/v1/auth/login"
        else -> challenge.matchEntire(requestPath)?.let { "/api/v1/auth/login/challenges/${it.groupValues[1]}/respond" }
      }
  }
}

data class AccountOutcome(
  val status: Int,
  val body: String,
)
