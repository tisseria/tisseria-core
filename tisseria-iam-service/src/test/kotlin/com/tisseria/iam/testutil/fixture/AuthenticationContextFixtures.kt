package com.tisseria.iam.testutil.fixture

import com.tisseria.iam.domain.model.AuthenticatedUser
import com.tisseria.iam.domain.model.Membership
import com.tisseria.iam.domain.model.MembershipOrigin
import com.tisseria.iam.domain.model.MembershipState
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
      membershipId = null,
      preferredUsername = claims.preferredUsername,
      email = claims.email,
      username = claims.username,
      productCode = "tisseria",
    )
  }

  fun aliceAuthMeJson(): JSONObject =
    JSONObject()
      .put("authenticated", true)
      .put("membershipId", JSONObject.NULL)
      .put("preferredUsername", "alice@tisseria.example")
      .put("email", "alice@tisseria.example")
      .put("username", "alice")
      .put("productCode", "tisseria")

  const val SUBJECT_ONLY = "aaaaaaaa-bbbb-4ccc-8ddd-eeeeeeeeeeee"

  fun subjectOnlyAccessTokenClaims(): UserTokenClaims =
    UserTokenClaims(
      subject = SUBJECT_ONLY,
      preferredUsername = null,
      email = null,
      username = SUBJECT_ONLY,
      tokenUse = "access",
      clientId = TISSERIA_HUMAN_CLIENT_ID,
    )

  fun andreMembership(tenantId: String = "local", membershipId: String = "11111111-2222-4333-8444-555555555555"): Membership =
    Membership(
      membershipId = membershipId,
      productId = "tisseria",
      tenantId = tenantId,
      roles = setOf("OWNER"),
      state = MembershipState.ACTIVE,
      origin = MembershipOrigin.GRANTED,
      externalId = SUBJECT_ONLY,
      username = "andre",
      firstName = "André",
      lastName = "Dupont",
    )

  fun otherTenantMembership(): Membership =
    andreMembership(tenantId = "other", membershipId = "22222222-3333-4444-8555-666666666666").copy(
      username = "marie",
      firstName = "Marie",
      lastName = "Martin",
    )

  fun expectedAndreUser(): AuthenticatedUser =
    AuthenticatedUser(
      authenticated = true,
      membershipId = "11111111-2222-4333-8444-555555555555",
      preferredUsername = null,
      email = null,
      username = "andre",
      productCode = "tisseria",
      membershipUsername = "andre",
      firstName = "André",
      lastName = "Dupont",
    )

  fun andreAuthMeJson(): JSONObject =
    JSONObject()
      .put("authenticated", true)
      .put("membershipId", "11111111-2222-4333-8444-555555555555")
      .put("preferredUsername", JSONObject.NULL)
      .put("email", JSONObject.NULL)
      .put("username", "andre")
      .put("firstName", "André")
      .put("lastName", "Dupont")
      .put("membershipUsername", "andre")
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