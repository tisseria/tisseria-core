package com.tisseria.iam.testutil.fixture

import com.tisseria.iam.domain.model.AuthenticatedUser
import com.tisseria.iam.domain.model.UserTokenClaims
import org.json.JSONObject

object AuthenticationContextFixtures {

  const val TISSERIA_HUMAN_CLIENT_ID = "6e2bvc08qgssveafoh8mpgkaqa"

  fun registeredHumanClientsForTests(): Map<String, String> =
    mapOf(TISSERIA_HUMAN_CLIENT_ID to "tisseria")

  fun aliceAccessTokenClaims(): UserTokenClaims =
    UserTokenClaims(
      subject = "550e8400-e29b-41d4-a716-446655440000",
      preferredUsername = "alice@tisseria.example",
      email = "alice@tisseria.example",
      username = "alice",
      tokenUse = "access",
      clientId = TISSERIA_HUMAN_CLIENT_ID,
    )

  fun unknownHumanClientClaims(): UserTokenClaims =
    aliceAccessTokenClaims().copy(clientId = "unregistered-human-client")

  fun idTokenClaims(): UserTokenClaims =
    aliceAccessTokenClaims().copy(tokenUse = "id")

  fun expectedAliceUser(): AuthenticatedUser {
    val claims = aliceAccessTokenClaims()
    return AuthenticatedUser(
      authenticated = true,
      userId = claims.subject,
      preferredUsername = claims.preferredUsername,
      email = claims.email,
      username = claims.username,
      productCode = "tisseria",
    )
  }

  fun aliceAuthMeJson(): JSONObject =
    JSONObject()
      .put("authenticated", true)
      .put("userId", "550e8400-e29b-41d4-a716-446655440000")
      .put("preferredUsername", "alice@tisseria.example")
      .put("email", "alice@tisseria.example")
      .put("username", "alice")
      .put("productCode", "tisseria")

  fun invalidTokenUseForbiddenJson(): JSONObject =
    JSONObject()
      .put("code", "INVALID_TOKEN_USE")
      .put("message", "JWT token_use must be access")

  fun unknownClientForbiddenJson(): JSONObject =
    JSONObject()
      .put("code", "UNKNOWN_CLIENT")
      .put("message", "Unknown human client_id: unregistered-human-client")
}