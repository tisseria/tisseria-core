package com.tisseria.iam.application.workflow

import com.tisseria.iam.domain.api.AuthenticationContextApi
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.AuthenticatedUser
import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.domain.model.UserTokenClaims
import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MachineClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MembershipRepositorySpi
import org.slf4j.LoggerFactory

class AuthenticationContextService(
  private val humanClientRegistry: HumanClientProductRegistrySpi,
  private val machineClientRegistry: MachineClientProductRegistrySpi,
  private val accessGuard: AccountAccessGuard,
  private val memberships: MembershipRepositorySpi? = null,
  private val actingProduct: HumanActingProduct? = null,
) : AuthenticationContextApi {

  override fun resolveFromTokenClaims(claims: UserTokenClaims, tenantId: String?): AuthenticatedUser {
    if (claims.tokenUse != "access") {
      log.warn("auth.context.rejected code={} tokenUse={}", IamErrorCode.INVALID_TOKEN_USE, claims.tokenUse)
      throw IamException(IamErrorCode.INVALID_TOKEN_USE, "JWT token_use must be access")
    }
    val clientId = claims.clientId?.trim().orEmpty()
    if (clientId.isEmpty()) {
      log.warn("auth.context.rejected code={}", IamErrorCode.UNKNOWN_CLIENT)
      throw IamException(IamErrorCode.UNKNOWN_CLIENT, "JWT client_id is required")
    }
    if (machineClientRegistry.productCodeForMachineClient(clientId) != null) {
      log.warn("auth.context.rejected code={} clientId={}", IamErrorCode.INVALID_CLIENT_TYPE, clientId)
      throw IamException(
        IamErrorCode.INVALID_CLIENT_TYPE,
        "Machine tokens cannot access user context",
      )
    }
    val productCode =
      actingProduct?.resolve(claims)
        ?: humanClientRegistry.productCodeForHumanClient(clientId)
        ?: run {
          log.warn("auth.context.rejected code={} clientId={}", IamErrorCode.UNKNOWN_CLIENT, clientId)
          throw IamException(IamErrorCode.UNKNOWN_CLIENT, "Unknown human client_id: $clientId")
        }
    accessGuard.assertTokenAllowed(claims.username, claims.subject, claims.issuedAt)
    val seat = resolveSeat(productCode, claims.subject, tenantId)
    return AuthenticatedUser(
      authenticated = true,
      membershipId = seat?.membershipId,
      preferredUsername = published(claims.preferredUsername, claims.subject),
      email = published(claims.email, claims.subject) ?: seat?.email,
      username = seat?.username ?: published(claims.username, claims.subject),
      productCode = productCode,
      membershipUsername = seat?.username,
      firstName = seat?.firstName,
      lastName = seat?.lastName,
    )
  }

  private fun resolveSeat(productCode: String, subject: String, tenantId: String?): Membership? {
    val active = memberships?.listActiveByProductAndExternalId(productCode, subject).orEmpty()
    val tenant = tenantId?.trim()?.takeIf { it.isNotEmpty() }
    if (tenant != null) {
      return active.singleOrNull { it.tenantId == tenant }
    }
    return active.singleOrNull()
  }

  private fun published(value: String?, subject: String): String? =
    value?.trim()?.takeIf { it.isNotEmpty() && it != subject }

  companion object {
    private val log = LoggerFactory.getLogger(AuthenticationContextService::class.java)
  }
}