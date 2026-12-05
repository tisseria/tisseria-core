package com.tisseria.iam.domain.api

import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.domain.model.UserTokenClaims

interface MembershipApi {
  fun list(caller: UserTokenClaims, tenantId: String): List<Membership>

  fun get(caller: UserTokenClaims, tenantId: String, userId: String): Membership

  fun create(caller: UserTokenClaims, tenantId: String, userId: String, roles: Set<String>): Membership

  fun suspend(caller: UserTokenClaims, tenantId: String, userId: String): Membership

  fun activate(caller: UserTokenClaims, tenantId: String, userId: String): Membership

  fun remove(caller: UserTokenClaims, tenantId: String, userId: String): Membership

  fun replaceRoles(caller: UserTokenClaims, tenantId: String, userId: String, roles: Set<String>): Membership
}
