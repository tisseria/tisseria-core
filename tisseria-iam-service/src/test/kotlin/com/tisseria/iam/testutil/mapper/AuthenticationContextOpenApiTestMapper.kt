package com.tisseria.iam.testutil.mapper

import com.tisseria.iam.domain.model.AuthenticatedUser
import com.tisseria.iam.generated.model.AuthenticatedUserResponse

object AuthenticationContextOpenApiTestMapper {

  fun AuthenticatedUserResponse.toDomainUser(): AuthenticatedUser =
    AuthenticatedUser(
      authenticated = authenticated,
      membershipId = membershipId,
      preferredUsername = preferredUsername,
      email = email,
      username = username,
      productCode = productCode,
      membershipUsername = membershipUsername,
      firstName = firstName,
      lastName = lastName,
    )
}