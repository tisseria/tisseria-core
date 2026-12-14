package com.tisseria.iam.infra.converter

import com.tisseria.iam.domain.model.AuthenticatedUser
import com.tisseria.iam.generated.model.AuthenticatedUserResponse
import org.springframework.stereotype.Component

@Component
class AuthenticatedUserOpenApiConverter {

  fun convert(user: AuthenticatedUser): AuthenticatedUserResponse =
    AuthenticatedUserResponse(
      authenticated = user.authenticated,
      productCode = user.productCode,
      membershipId = user.membershipId,
      preferredUsername = user.preferredUsername,
      email = user.email,
      username = user.username,
      firstName = user.firstName,
      lastName = user.lastName,
      membershipUsername = user.membershipUsername,
    )
}