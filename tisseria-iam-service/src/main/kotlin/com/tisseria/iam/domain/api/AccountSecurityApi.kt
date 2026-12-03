package com.tisseria.iam.domain.api

import java.time.Instant

interface AccountSecurityApi {
  fun markCompromised(userKeys: Set<String>)

  fun assertTokenAllowed(username: String?, subject: String, issuedAt: Instant?)
}
