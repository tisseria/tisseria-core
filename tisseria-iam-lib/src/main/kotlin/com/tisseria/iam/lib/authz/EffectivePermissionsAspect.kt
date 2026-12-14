package com.tisseria.iam.lib.authz

import com.tisseria.iam.lib.jwt.TisseriaJwtClaimNames
import org.aspectj.lang.ProceedingJoinPoint
import org.aspectj.lang.annotation.Around
import org.aspectj.lang.annotation.Aspect
import org.aspectj.lang.reflect.MethodSignature
import org.springframework.aop.support.AopUtils
import org.springframework.core.DefaultParameterNameDiscoverer
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken

@Aspect
class EffectivePermissionsAspect(
  private val checker: EffectivePermissionChecker?,
) {
  private val parameterNames = DefaultParameterNameDiscoverer()

  @Around(
    "@annotation(com.tisseria.iam.lib.authz.RequireAllEffectivePermissions) || " +
      "@annotation(com.tisseria.iam.lib.authz.RequireAnyEffectivePermissions) || " +
      "@annotation(com.tisseria.iam.lib.authz.VerifyProductEligibility)",
  )
  fun check(joinPoint: ProceedingJoinPoint): Any? {
    val signature = joinPoint.signature as MethodSignature
    val method = AopUtils.getMostSpecificMethod(signature.method, joinPoint.target.javaClass)
    val all = method.getAnnotation(RequireAllEffectivePermissions::class.java)
    val any = method.getAnnotation(RequireAnyEffectivePermissions::class.java)
    val eligibility = method.getAnnotation(VerifyProductEligibility::class.java)
    if ((all == null) == (any == null)) {
      throw AccessDeniedException("Exactly one effective permission policy is required")
    }
    val permissions = (all?.value ?: any!!.value).map { it.trim() }.toSet()
    if (permissions.isEmpty() || "" in permissions) {
      throw AccessDeniedException("Invalid effective permission policy")
    }
    val names = parameterNames.getParameterNames(method) ?: signature.parameterNames
    fun argument(name: String): String =
      when (val value = joinPoint.args.getOrNull(names?.indexOf(name) ?: -1)) {
        is String -> value
        else -> ""
      }
    val tenant = argument("tenantId").trim().let { if (eligibility == null) signedTenant(it) else it }
    val optionalTenant = all?.allowOptionalTenant == true && eligibility != null
    val allowMissingTenant = any?.allowMissingTenant == true
    if (tenant.isBlank() && !allowMissingTenant && !optionalTenant) throw AccessDeniedException("Missing tenant context")
    val checker = checker ?: throw AccessDeniedException("No effective permission checker configured")
    val match = if (all != null) PermissionMatch.ALL else PermissionMatch.ANY
    if (allowMissingTenant) {
      if (all != null || eligibility == null) throw AccessDeniedException("Invalid grant administration policy")
      val source = argument("sourceProductId")
      val subject = argument("subject")
      val target = argument(eligibility.productParameter)
      if (source.isBlank() || subject.isBlank() || target.isBlank() ||
        source != source.trim() || subject != subject.trim() || target != target.trim()
      ) {
        throw AccessDeniedException("Invalid grant administration context")
      }
      checker.assertGrantAdministration(permissions, match, source, subject, target)
      return joinPoint.proceed()
    }
    if (eligibility != null) {
      if (all?.allowWithoutMembership == true || eligibility.productParameter == "tenantId") {
        throw AccessDeniedException("Invalid explicit product policy")
      }
      val product = argument(eligibility.productParameter)
      if (product.isBlank() || product != product.trim()) {
        throw AccessDeniedException("Invalid product or tenant context")
      }
      if (tenant.isBlank() && optionalTenant) {
        checker.assertProductEligible(null, product)
      } else {
        checker.assertGrantedForProduct(permissions, tenant, product, match)
      }
    } else {
      checker.assertGranted(permissions, tenant, all?.allowWithoutMembership == true, match)
    }
    return joinPoint.proceed()
  }

  private fun signedTenant(argument: String): String {
    val jwt = (SecurityContextHolder.getContext().authentication as? JwtAuthenticationToken)?.token ?: return argument
    val signed = jwt.getClaimAsString(TisseriaJwtClaimNames.TENANT_ID)?.trim().orEmpty()
    if (signed.isEmpty()) return argument
    if (argument.isNotEmpty() && argument != signed) throw AccessDeniedException("Tenant does not match token")
    return signed
  }
}