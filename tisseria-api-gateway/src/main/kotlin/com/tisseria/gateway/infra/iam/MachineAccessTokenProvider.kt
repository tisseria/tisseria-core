package com.tisseria.gateway.infra.iam

import com.tisseria.gateway.config.GatewayProperties
import org.slf4j.LoggerFactory
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.util.LinkedMultiValueMap
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientResponseException
import java.time.Instant

@Component
class MachineAccessTokenProvider(
  private val restClientBuilder: RestClient.Builder,
  private val properties: GatewayProperties,
) {
  @Volatile
  private var cached: CachedToken? = null

  fun bearerToken(): String? {
    val auth = properties.machineAuth
    if (!auth.enabled()) {
      return null
    }
    val now = Instant.now()
    cached?.let { existing ->
      if (existing.expiresAt.isAfter(now.plusSeconds(30))) {
        return existing.value
      }
    }
    return synchronized(this) {
      val again = cached
      if (again != null && again.expiresAt.isAfter(Instant.now().plusSeconds(30))) {
        return again.value
      }
      val fresh = fetchToken(auth)
      cached = fresh
      fresh.value
    }
  }

  private fun fetchToken(auth: GatewayProperties.MachineAuth): CachedToken {
    val form =
      LinkedMultiValueMap<String, String>().apply {
        add("grant_type", "client_credentials")
        add("client_id", auth.clientId)
        add("client_secret", auth.clientSecret)
        add("scope", auth.scope)
      }
    try {
      val response =
        restClientBuilder
          .build()
          .post()
          .uri(auth.tokenUri)
          .contentType(MediaType.APPLICATION_FORM_URLENCODED)
          .body(form)
          .retrieve()
          .body(OAuthTokenResponse::class.java)
          ?: error("Empty token response from ${auth.tokenUri}")
      val lifetime = response.expires_in.coerceAtLeast(60)
      return CachedToken(
        value = response.access_token,
        expiresAt = Instant.now().plusSeconds(lifetime),
      )
    } catch (ex: RestClientResponseException) {
      log.error("gateway.machine_token.failed status={} body={}", ex.statusCode.value(), ex.responseBodyAsString)
      throw ex
    }
  }

  private data class CachedToken(
    val value: String,
    val expiresAt: Instant,
  )

  companion object {
    private val log = LoggerFactory.getLogger(MachineAccessTokenProvider::class.java)
  }
}