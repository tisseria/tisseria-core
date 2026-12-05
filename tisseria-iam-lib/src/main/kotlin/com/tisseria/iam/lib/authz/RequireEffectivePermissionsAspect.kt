package com.tisseria.iam.lib.authz

import org.aspectj.lang.ProceedingJoinPoint
import org.aspectj.lang.annotation.Around
import org.aspectj.lang.annotation.Aspect
import org.aspectj.lang.reflect.MethodSignature

@Aspect
class RequireEffectivePermissionsAspect(
  private val checker: EffectivePermissionChecker,
) {

  @Around("@annotation(required)")
  fun check(joinPoint: ProceedingJoinPoint, required: RequireEffectivePermissions): Any? {
    val permissions = required.value.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    if (permissions.isEmpty()) {
      return joinPoint.proceed()
    }
    checker.assertGranted(permissions, tenantId(joinPoint), required.allowWithoutMembership)
    return joinPoint.proceed()
  }

  private fun tenantId(joinPoint: ProceedingJoinPoint): String {
    val signature = joinPoint.signature
    if (signature is MethodSignature) {
      val index = signature.parameterNames?.indexOf("tenantId") ?: -1
      if (index >= 0) {
        return joinPoint.args.getOrNull(index)?.toString()?.trim().orEmpty()
      }
    }
    return joinPoint.args.firstOrNull { it is String }?.toString()?.trim().orEmpty()
  }
}
