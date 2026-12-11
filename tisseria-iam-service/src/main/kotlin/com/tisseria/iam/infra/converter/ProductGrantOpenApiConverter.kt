package com.tisseria.iam.infra.converter

import com.tisseria.iam.domain.api.ProductGrant
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.generated.model.ProductGrant as ProductGrantDto
import com.tisseria.iam.generated.model.ProductGrantDecision
import org.springframework.stereotype.Component

@Component
class ProductGrantOpenApiConverter {
  fun fromRequest(request: ProductGrantDto): ProductGrant {
    val ids = request.tenantIds.toSet()
    if (ids.size != request.tenantIds.size) {
      throw IamException(IamErrorCode.INVALID_REQUEST, "Duplicate tenant IDs")
    }
    return ProductGrant(request.productGlobal, ids)
  }

  fun toResponse(grant: ProductGrant): ProductGrantDto =
    ProductGrantDto(grant.productGlobal, grant.tenantIds.sorted())

  fun toDecision(allowed: Boolean): ProductGrantDecision = ProductGrantDecision(allowed)
}
