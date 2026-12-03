package com.tisseria.iam.tester

/**
 * Actions transport Spring Security (hors port domaine).
 * Scénarios dans [com.tisseria.iam.usecase.AuthenticationContextTransportUseCase] — IT uniquement.
 */
interface AuthenticationContextHttpTester {

  fun assertUnauthorized()
}