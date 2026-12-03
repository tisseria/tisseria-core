package com.tisseria.iam.infra.converter

import com.tisseria.iam.domain.model.AccessContext
import com.tisseria.iam.domain.model.RestrictionReason
import com.tisseria.iam.generated.model.AccessContextResponse
import com.tisseria.iam.generated.model.RestrictedPermissionResponse
import java.time.ZoneOffset
import org.springframework.stereotype.Component

@Component
class EffectiveAccessOpenApiConverter {

  fun convert(context: AccessContext): AccessContextResponse =
    AccessContextResponse(
      productId = context.productId,
      tenantId = context.tenantId,
      userId = context.userId,
      membershipId = context.membershipId,
      roles = context.roles,
      effectivePermissions = context.effectivePermissions,
      restrictedPermissions =
        context.restrictedPermissions.map { item ->
          RestrictedPermissionResponse(
            permission = item.permission,
            reason = mapReason(item.reason),
            expiredAt = item.expiredAt?.atOffset(ZoneOffset.UTC),
          )
        },
      validUntil = context.validUntil.atOffset(ZoneOffset.UTC),
    )

  private fun mapReason(reason: RestrictionReason): RestrictedPermissionResponse.Reason =
    when (reason) {
      RestrictionReason.SUBSCRIPTION_EXPIRED -> RestrictedPermissionResponse.Reason.SUBSCRIPTION_EXPIRED
      RestrictionReason.TRIAL_EXPIRED -> RestrictedPermissionResponse.Reason.TRIAL_EXPIRED
      RestrictionReason.OPTION_EXPIRED -> RestrictedPermissionResponse.Reason.OPTION_EXPIRED
      RestrictionReason.PLAN_REQUIRED -> RestrictedPermissionResponse.Reason.PLAN_REQUIRED
      RestrictionReason.OPTION_REQUIRED -> RestrictedPermissionResponse.Reason.OPTION_REQUIRED
    }
}
