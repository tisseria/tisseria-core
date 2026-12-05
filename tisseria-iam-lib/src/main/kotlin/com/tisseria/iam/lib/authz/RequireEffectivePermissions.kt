package com.tisseria.iam.lib.authz

@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
@MustBeDocumented
annotation class RequireEffectivePermissions(
  vararg val value: String,
  val allowWithoutMembership: Boolean = false,
)
