package com.tisseria.iam.lib.authz

/**
 * Binds a method's effective permission policy to its explicit product argument.
 * The argument selects a target; it is not evidence that the caller may access it.
 */
@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
@MustBeDocumented
annotation class VerifyProductEligibility(val productParameter: String = "productId")
