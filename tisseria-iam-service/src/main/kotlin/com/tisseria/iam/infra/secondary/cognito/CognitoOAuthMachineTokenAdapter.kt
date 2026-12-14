package com.tisseria.iam.infra.secondary.cognito

import tools.jackson.databind.ObjectMapper
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.HumanLoginTokens
import com.tisseria.iam.domain.spi.CognitoMachineTokenSpi
import org.slf4j.LoggerFactory
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientResponseException

@Component
class CognitoOAuthMachineTokenAdapter(
  restClientBuilder: RestClient.Builder,
  private val objectMapper: ObjectMapper,
) : CognitoMachineTokenSpi {

  private val restClient = restClientBuilder.build()

  override fun fetchClientCredentialsToken(
    tokenUri: String,
    clientId: String,
    clientSecret: String,
    scope: String,
  ): HumanLoginTokens {
    val body =
      "grant_type=client_credentials&client_id=${encode(clientId)}&client_secret=${encode(clientSecret)}&scope=${encode(scope)}"
    try {
      val responseBody =
        restClient
          .post()
          .uri(tokenUri.trim())
          .contentType(MediaType.APPLICATION_FORM_URLENCODED)
          .body(body)
          .retrieve()
          .body(String::class.java)
          ?: throw IamException(IamErrorCode.INVALID_CREDENTIALS, "Cognito token endpoint returned empty body")
      @Suppress("UNCHECKED_CAST")
      val json = objectMapper.readValue(responseBody, Map::class.java) as Map<String, Any>
      val accessToken =
        json["access_token"]?.toString()
          ?: throw IamException(IamErrorCode.INVALID_CREDENTIALS, "Cognito access_token missing")
      val expiresIn = (json["expires_in"] as? Number)?.toInt() ?: 0
      return HumanLoginTokens(
        accessToken = accessToken,
        tokenType = json["token_type"]?.toString() ?: "Bearer",
        expiresInSeconds = expiresIn,
        refreshToken = null,
      )
    } catch (ex: IamException) {
      throw ex
    } catch (ex: RestClientResponseException) {
      log.warn("cognito.m2m.rejected status={}", ex.statusCode.value())
      throw IamException(IamErrorCode.INVALID_CREDENTIALS, "Cognito client_credentials failed")
    } catch (ex: Exception) {
      log.error("cognito.m2m.failed", ex)
      throw IamException(IamErrorCode.INVALID_CREDENTIALS, "Cognito client_credentials failed")
    }
  }

  private fun encode(value: String): String =
    java.net.URLEncoder.encode(value, Charsets.UTF_8)

  companion object {
    private val log = LoggerFactory.getLogger(CognitoOAuthMachineTokenAdapter::class.java)
  }
}