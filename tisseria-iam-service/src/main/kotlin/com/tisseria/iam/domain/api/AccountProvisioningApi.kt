package com.tisseria.iam.domain.api

import com.tisseria.iam.domain.model.ProvisionedAccount
import com.tisseria.iam.domain.model.UserTokenClaims

interface AccountProvisioningApi {
  fun open(
    caller: UserTokenClaims,
    username: String,
    email: String,
    password: String,
    consumerReference: String,
    membershipUsername: String? = null,
    firstName: String? = null,
    lastName: String? = null,
    phoneNumber: String? = null,
  ): ProvisionedAccount
}
