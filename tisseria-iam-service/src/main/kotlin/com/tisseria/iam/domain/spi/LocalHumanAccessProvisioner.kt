package com.tisseria.iam.domain.spi

/** Profil local uniquement : provisioning démo identité + membership. */
fun interface LocalHumanAccessProvisioner {
  fun ensureHumanPrincipal(productId: String, cognitoSubject: String)
}