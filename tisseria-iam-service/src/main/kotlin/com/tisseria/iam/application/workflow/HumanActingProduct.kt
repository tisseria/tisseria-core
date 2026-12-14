package com.tisseria.iam.application.workflow

import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.UserTokenClaims
import com.tisseria.iam.domain.spi.ActingProductRequestSpi
import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MachineClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MembershipRepositorySpi

/**
 * Le jeton Cognito identifie la personne. L'en-tête X-Tisseria-Product choisit le produit
 * servi par cette requête lorsque la personne y a un siège actif.
 */
class HumanActingProduct(
  private val humanClients: HumanClientProductRegistrySpi,
  private val machineClients: MachineClientProductRegistrySpi,
  private val memberships: MembershipRepositorySpi,
  private val request: ActingProductRequestSpi,
) {
  fun resolve(claims: UserTokenClaims): String {
    if (claims.tokenUse != "access") {
      throw IamException(IamErrorCode.INVALID_TOKEN_USE, "JWT token_use must be access")
    }
    val clientId = claims.clientId?.trim().orEmpty()
    if (clientId.isEmpty()) {
      throw IamException(IamErrorCode.UNKNOWN_CLIENT, "JWT client_id is required")
    }
    if (machineClients.productCodeForMachineClient(clientId) != null) {
      throw IamException(IamErrorCode.INVALID_CLIENT_TYPE, "A human access token is required")
    }
    val tokenProduct =
      humanClients.productCodeForHumanClient(clientId)?.trim()?.lowercase()
        ?: throw IamException(IamErrorCode.UNKNOWN_CLIENT, "Unknown human client_id")
    val requested =
      request.requestedProduct()?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        ?: claims.productId?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        ?: return tokenProduct
    if (requested == tokenProduct) return tokenProduct
    if (!requested.matches(PRODUCT_CODE) || humanClients.humanClientIdForProduct(requested) == null) {
      throw IamException(IamErrorCode.INVALID_REQUEST, "Unknown product")
    }
    val subject = claims.subject.trim()
    if (subject.isEmpty() || memberships.listActiveByProductAndExternalId(requested, subject).isEmpty()) {
      throw IamException(IamErrorCode.ACCESS_DENIED, "No active seat on this product")
    }
    return requested
  }

  companion object {
    private val PRODUCT_CODE = Regex("[a-z][a-z0-9_]{1,31}")
  }
}
