package com.tisseria.iam.application.workflow

import com.tisseria.iam.domain.api.SessionLifecycleApi
import com.tisseria.iam.domain.exception.AuthenticationFailures
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.HumanLoginTokens
import com.tisseria.iam.domain.model.UserTokenClaims
import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi
import com.tisseria.iam.domain.spi.HumanLoginClientRegistrySpi
import com.tisseria.iam.domain.spi.IdentityProviderPort
import com.tisseria.iam.domain.spi.MachineClientProductRegistrySpi
import org.slf4j.LoggerFactory

class SessionLifecycleService(
  private val humanClients: HumanClientProductRegistrySpi,
  private val machineClients: MachineClientProductRegistrySpi,
  private val loginClients: HumanLoginClientRegistrySpi,
  private val identities: IdentityProviderPort,
) : SessionLifecycleApi {

  override fun refresh(productCode: String, username: String, refreshToken: String): HumanLoginTokens {
    val product = required(productCode, "productCode")
    val user = required(username, "username")
    val token = refreshToken.trim()
    if (token.isEmpty()) {
      throw AuthenticationFailures.exception(IamErrorCode.INVALID_CREDENTIALS)
    }
    val client =
      loginClients.loginClientForProduct(product)
        ?: throw AuthenticationFailures.exception(IamErrorCode.UNKNOWN_PRODUCT)
    val renewed = identities.refresh(client, user, token)
    log.info("auth.session.refreshed product={} username={}", product, user)
    return renewed
  }

  override fun logout(caller: UserTokenClaims) {
    if (caller.tokenUse != "access") {
      throw IamException(IamErrorCode.INVALID_TOKEN_USE, "JWT token_use must be access")
    }
    val clientId = caller.clientId?.trim().orEmpty()
    if (clientId.isEmpty()) {
      throw IamException(IamErrorCode.UNKNOWN_CLIENT, "JWT client_id is required")
    }
    if (machineClients.productCodeForMachineClient(clientId) != null) {
      log.warn("auth.session.rejected reason=machine_token")
      throw IamException(IamErrorCode.INVALID_CLIENT_TYPE, "Logout requires a human access token")
    }
    val product =
      humanClients.productCodeForHumanClient(clientId)?.trim()?.lowercase()
        ?: throw IamException(IamErrorCode.UNKNOWN_CLIENT, "Unknown human client_id")
    val client =
      loginClients.loginClientForProduct(product)
        ?: throw AuthenticationFailures.exception(IamErrorCode.UNKNOWN_PRODUCT)
    val username = caller.username?.trim().orEmpty().ifEmpty { null }
      ?: throw IamException(IamErrorCode.INVALID_REQUEST, "username is required")
    identities.revokeSessions(client.userPoolId, username)
    log.info("auth.session.revoked product={} username={}", product, username)
  }

  private fun required(value: String, name: String): String {
    val normalized = value.trim()
    if (normalized.isEmpty()) {
      throw IamException(IamErrorCode.INVALID_REQUEST, "$name is required")
    }
    return normalized
  }

  companion object {
    private val log = LoggerFactory.getLogger(SessionLifecycleService::class.java)
  }
}
