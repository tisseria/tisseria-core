package com.tisseria.iam.infra.converter

import com.tisseria.iam.domain.model.ProvisionedAccount
import com.tisseria.iam.generated.model.ProvisionedAccountResponse
import org.springframework.stereotype.Component

@Component
class ProvisionedAccountOpenApiConverter {
  fun convert(account: ProvisionedAccount): ProvisionedAccountResponse =
    ProvisionedAccountResponse(
      userId = account.userId,
      tenantId = account.tenantId,
      membershipId = account.membershipId,
      role = account.role,
      origin = ProvisionedAccountResponse.Origin.ACCOUNT_OPENING,
    )
}
