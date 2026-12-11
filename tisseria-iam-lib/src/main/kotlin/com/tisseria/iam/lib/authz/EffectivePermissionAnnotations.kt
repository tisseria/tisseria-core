package com.tisseria.iam.lib.authz

@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
@MustBeDocumented
annotation class RequireAllEffectivePermissions(
  vararg val value: String,
  val allowWithoutMembership: Boolean = false,
  /** When set with @VerifyProductEligibility, a blank tenant only checks eligibility (no effective permission assertion). */
  val allowOptionalTenant: Boolean = false,
)

@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
@MustBeDocumented
annotation class RequireAnyEffectivePermissions(
  vararg val value: String,
  /** Grant administration routes have no tenant in the path; the checker resolves scope from the grant key. */
  val allowMissingTenant: Boolean = false,
)