package com.tisseria.iam.testutil.fluent

import com.tisseria.iam.domain.model.AccessContext
import com.tisseria.iam.domain.model.RestrictedPermission
import com.tisseria.iam.domain.model.RestrictionReason
import java.time.Instant
import org.assertj.core.api.Assertions.assertThat

class EffectiveAccessTesterResult(
  private val context: AccessContext,
) {
  fun assertIdentity(productId: String, tenantId: String, userId: String, membershipId: String): EffectiveAccessTesterResult {
    assertThat(context.productId).isEqualTo(productId)
    assertThat(context.tenantId).isEqualTo(tenantId)
    assertThat(context.userId).isEqualTo(userId)
    assertThat(context.membershipId).isEqualTo(membershipId)
    return this
  }

  fun assertRoles(vararg expected: String): EffectiveAccessTesterResult {
    assertThat(context.roles).containsExactlyInAnyOrder(*expected)
    return this
  }

  fun assertEffectivePermissions(vararg expected: String): EffectiveAccessTesterResult {
    assertThat(context.effectivePermissions).containsExactlyInAnyOrder(*expected)
    assertDisjoint()
    return this
  }

  fun assertNoRestrictions(): EffectiveAccessTesterResult {
    assertThat(context.restrictedPermissions).isEmpty()
    return this
  }

  fun assertRestricted(
    permission: String,
    reason: RestrictionReason,
    expiredAt: Instant? = null,
  ): EffectiveAccessTesterResult {
    assertThat(context.restrictedPermissions)
      .contains(RestrictedPermission(permission = permission, reason = reason, expiredAt = expiredAt))
    assertDisjoint()
    return this
  }

  fun assertValidUntil(expected: Instant): EffectiveAccessTesterResult {
    assertThat(context.validUntil).isEqualTo(expected)
    return this
  }

  private fun assertDisjoint() {
    val restrictedNames = context.restrictedPermissions.map { it.permission }.toSet()
    assertThat(context.effectivePermissions.toSet().intersect(restrictedNames)).isEmpty()
  }
}
