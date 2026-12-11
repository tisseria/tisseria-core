package com.tisseria.iam.infra.converter

import com.tisseria.iam.domain.model.AuthenticatedUser
import com.tisseria.iam.generated.model.AuthenticatedUserResponse
import org.springframework.stereotype.Component

@Component
class AuthenticatedUserOpenApiConverter {

  fun convert(user: AuthenticatedUser): AuthenticatedUserResponse =
    AuthenticatedUserResponse(
      authenticated = user.authenticated,
      userId = user.userId,
      preferredUsername = user.preferredUsername,
      email = user.email,
      username = user.username,
      productCode = user.productCode,
      membershipUsername = user.membershipUsername,
    )
}