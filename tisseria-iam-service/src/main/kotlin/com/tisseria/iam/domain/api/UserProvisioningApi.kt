package com.tisseria.iam.domain.api

interface UserProvisioningApi {
  fun provision(username: String, password: String, productCode: String, email: String)
}
