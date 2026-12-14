package com.tisseria.iam.infra.converter

import com.tisseria.iam.domain.model.CallerType
import com.tisseria.iam.domain.model.ProductIdentityMapping
import com.tisseria.iam.domain.model.RegisteredClient
import com.tisseria.iam.generated.model.InternalClientRegistryResponse
import com.tisseria.iam.generated.model.RegisteredClientResponse
import com.tisseria.iam.generated.model.ResolvedInternalIdentityResponse
import org.springframework.stereotype.Component

@Component
class GatewayInternalOpenApiConverter {

  fun toClientRegistry(clients: List<RegisteredClient>): InternalClientRegistryResponse =
    InternalClientRegistryResponse(
      clients =
        clients.map { client ->
          RegisteredClientResponse(
            clientId = client.clientId,
            productId = client.productId,
            callerType =
              when (client.callerType) {
                CallerType.H2M -> RegisteredClientResponse.CallerType.H2M
                CallerType.M2M -> RegisteredClientResponse.CallerType.M2M
              },
          )
        },
    )

  fun toResolvedIdentity(mapping: ProductIdentityMapping): ResolvedInternalIdentityResponse =
    ResolvedInternalIdentityResponse(
      productId = mapping.productId,
      subject = mapping.subject,
      membershipId = mapping.membershipId,
      tenantId = mapping.tenantId,
    )
}
