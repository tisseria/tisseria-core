package com.tisseria.iam.domain.api

import com.tisseria.iam.domain.model.HumanLoginTokens

interface MachineTokenApi {
  fun issueToken(productCode: String): HumanLoginTokens
}