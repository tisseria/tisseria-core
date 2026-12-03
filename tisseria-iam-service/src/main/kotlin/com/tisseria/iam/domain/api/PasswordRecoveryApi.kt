package com.tisseria.iam.domain.api

interface PasswordRecoveryApi {
  fun requestReset(username: String, productCode: String)

  fun confirmReset(username: String, productCode: String, code: String, newPassword: String)
}
