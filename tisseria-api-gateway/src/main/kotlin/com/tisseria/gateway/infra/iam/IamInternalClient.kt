package com.tisseria.gateway.infra.iam

import com.tisseria.gateway.config.GatewayProperties
import com.tisseria.gateway.infra.registry.CallerType
import com.tisseria.gateway.infra.registry.RegisteredClient
import com.tisseria.gateway.infra.registry.ResolvedIdentity
import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientResponseException
import java.time.Instant

@Component
class IamInternalClient(
  restClientBuilder: RestClient.Builder,
  private val properties: GatewayProperties,
  private val machineAccessTokenProvider: MachineAccessTokenProvider,
) {
  private val iamClient: RestClient =
    restClientBuilder
      .baseUrl(properties.services.iam.trimEnd('/'))
      .build()

  fun listRegisteredClients(): List<RegisteredClient> {
    val bearer = requireBearer()
    return try {
      val response =
        iamClient
          .get()
          .uri("/internal/v1/clients")
          .header("Authorization", "Bearer $bearer")
          .retrieve()
          .body(InternalClientRegistryResponse::class.java)
          ?: return emptyList()
      response.clients.mapNotNull { dto -> dto.toRegisteredClient() }
    } catch (ex: RestClientResponseException) {
      log.error(
        "gateway.iam.list_clients.failed status={} body={}",
        ex.statusCode.value(),
        ex.responseBodyAsString,
      )
      throw ex
    }
  }

  fun resolveIdentity(productId: String, subject: String): ResolvedIdentity? {
    val bearer = requireBearer()
    return try {
      val response =
        iamClient
          .get()
          .uri { builder ->
            builder
              .path("/internal/v1/identities/resolve")
              .queryParam("productId", productId)
              .queryParam("subject", subject)
              .build()
          }
          .header("Authorization", "Bearer $bearer")
          .retrieve()
          .body(ResolvedInternalIdentityResponse::class.java)
          ?: return null
      ResolvedIdentity(
        productId = response.productId,
        subject = response.subject,
        userId = response.membershipId,
        tenantId = response.tenantId?.trim()?.takeIf { it.isNotEmpty() },
      )
    } catch (ex: RestClientResponseException) {
      if (ex.statusCode == HttpStatus.NOT_FOUND) {
        return null
      }
      log.error(
        "gateway.iam.resolve_identity.failed product={} status={}",
        productId,
        ex.statusCode.value(),
      )
      throw ex
    }
  }

  fun isRevoked(subject: String, issuedAt: Instant?): Boolean {
    val bearer = requireBearer()
    val response =
      iamClient
        .get()
        .uri { builder ->
          builder
            .path("/internal/v1/revocations/check")
            .queryParam("subject", subject)
            .apply {
              if (issuedAt != null) {
                queryParam("issuedAt", issuedAt)
              }
            }
            .build()
        }
        .header("Authorization", "Bearer $bearer")
        .retrieve()
        .body(GatewayRevocationResponse::class.java)
        ?: error("Empty revocation response from IAM")
    return response.revoked
  }

  fun canCallIam(): Boolean = properties.machineAuth.enabled()

  private fun requireBearer(): String =
    machineAccessTokenProvider.bearerToken()
      ?: error("Machine authentication is not configured (tisseria.gateway.machine-auth)")

  private fun RegisteredClientDto.toRegisteredClient(): RegisteredClient? {
    val clientId = clientId.trim()
    val productId = productId.trim().lowercase()
    if (clientId.isEmpty() || productId.isEmpty()) {
      return null
    }
    val callerType =
      when (callerType.trim().uppercase()) {
        "H2M" -> CallerType.H2M
        "M2M" -> CallerType.M2M
        else -> return null
      }
    return RegisteredClient(clientId = clientId, productId = productId, callerType = callerType)
  }

  companion object {
    private val log = LoggerFactory.getLogger(IamInternalClient::class.java)
  }
}