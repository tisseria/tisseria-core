package com.tisseria.iam.application.workflow

import com.tisseria.iam.domain.api.GatewayInternalApi
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.CallerType
import com.tisseria.iam.domain.model.ProductIdentityMapping
import com.tisseria.iam.domain.model.RegisteredClient
import com.tisseria.iam.domain.model.UserTokenClaims
import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MachineClientProductRegistrySpi
import com.tisseria.iam.domain.spi.MembershipRepositorySpi
import org.slf4j.LoggerFactory

class GatewayInternalService(
  private val humanClientRegistry: HumanClientProductRegistrySpi,
  private val machineClientRegistry: MachineClientProductRegistrySpi,
  private val memberships: MembershipRepositorySpi,
  private val requiredScope: String = DEFAULT_REQUIRED_SCOPE,
) : GatewayInternalApi {

  override fun listRegisteredClients(callerClaims: UserTokenClaims): List<RegisteredClient> {
    requireAuthorizedMachineCaller(callerClaims)
    val humans =
      humanClientRegistry.registeredHumanClientIds().mapNotNull { clientId ->
        humanClientRegistry.productCodeForHumanClient(clientId)?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }?.let { product ->
          RegisteredClient(clientId = clientId.trim(), productId = product, callerType = CallerType.H2M)
        }
      }
    val machines =
      machineClientRegistry.registeredMachineClientIds().mapNotNull { clientId ->
        machineClientRegistry.productCodeForMachineClient(clientId)?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }?.let { product ->
          RegisteredClient(clientId = clientId.trim(), productId = product, callerType = CallerType.M2M)
        }
      }
    return (humans + machines).sortedWith(
      compareBy<RegisteredClient> { it.productId }
        .thenBy { it.callerType.name }
        .thenBy { it.clientId },
    )
  }

  override fun resolveIdentity(
    callerClaims: UserTokenClaims,
    productId: String,
    subject: String,
  ): ProductIdentityMapping {
    requireAuthorizedMachineCaller(callerClaims)
    val normalizedProduct = productId.trim().lowercase()
    val normalizedSubject = subject.trim()
    if (normalizedProduct.isEmpty() || normalizedSubject.isEmpty()) {
      throw IamException(IamErrorCode.INVALID_REQUEST, "productId and subject are required")
    }
    val activeMemberships = memberships.listActiveByProductAndExternalId(normalizedProduct, normalizedSubject)
    return when (activeMemberships.size) {
      0 -> {
        log.warn("iam.internal.identity.not_found product={}", normalizedProduct)
        throw IamException(IamErrorCode.IDENTITY_NOT_FOUND, "No active membership for product and subject")
      }
      1 -> {
        val seat = activeMemberships.single()
        ProductIdentityMapping(
          productId = normalizedProduct,
          subject = normalizedSubject,
          membershipId = seat.membershipId,
          tenantId = seat.tenantId,
        )
      }
      else -> {
        log.warn("iam.internal.identity.ambiguous product={} subject={}", normalizedProduct, normalizedSubject)
        throw IamException(IamErrorCode.IDENTITY_NOT_FOUND, "Multiple active memberships for product and subject")
      }
    }
  }

  override fun authorizeMachineCaller(callerClaims: UserTokenClaims) {
    requireAuthorizedMachineCaller(callerClaims)
  }

  private fun requireAuthorizedMachineCaller(claims: UserTokenClaims) {
    if (claims.tokenUse != "access") {
      throw IamException(IamErrorCode.INVALID_TOKEN_USE, "JWT token_use must be access")
    }
    val clientId = claims.clientId?.trim().orEmpty()
    if (clientId.isEmpty()) {
      throw IamException(IamErrorCode.UNKNOWN_CLIENT, "JWT client_id is required")
    }
    if (humanClientRegistry.productCodeForHumanClient(clientId) != null) {
      throw IamException(IamErrorCode.INVALID_CLIENT_TYPE, "Human tokens cannot access internal gateway endpoints")
    }
    if (machineClientRegistry.productCodeForMachineClient(clientId) == null) {
      throw IamException(IamErrorCode.UNKNOWN_CLIENT, "Unknown machine client_id: $clientId")
    }
    val scope = requiredScope.trim()
    if (scope.isNotEmpty() && scope !in claims.scopes) {
      log.warn("iam.internal.scope_missing clientId={} requiredScope={}", clientId, scope)
      throw IamException(IamErrorCode.INSUFFICIENT_SCOPE, "Required scope missing: $scope")
    }
  }

  companion object {
    const val DEFAULT_REQUIRED_SCOPE: String = "tisseria-iam/gateway-internal"
    private val log = LoggerFactory.getLogger(GatewayInternalService::class.java)
  }
}