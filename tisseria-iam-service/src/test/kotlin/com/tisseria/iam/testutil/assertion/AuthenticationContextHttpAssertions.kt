package com.tisseria.iam.testutil.assertion

import org.hamcrest.Matchers.nullValue
import org.json.JSONObject
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActions
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

object AuthenticationContextHttpAssertions {

  fun MockMvc.getAuthMe(): ResultActions =
    perform(
      get("/api/v1/auth/me")
        .accept("application/json"),
    )

  fun ResultActions.expectAuthMeHttpContract(expected: JSONObject): ResultActions =
    andExpect(status().isOk)
      .andExpect(jsonPath("$.authenticated").value(expected.getBoolean("authenticated")))
      .andExpect(jsonPath("$.userId").doesNotExist())
      .andExpect(jsonPath("$.productCode").value(expected.getString("productCode")))
      .also { assertJsonString(expected, "membershipId") }
      .also { assertJsonString(expected, "preferredUsername") }
      .also { assertJsonString(expected, "email") }
      .also { assertJsonString(expected, "username") }
      .also { assertJsonString(expected, "firstName") }
      .also { assertJsonString(expected, "lastName") }
      .also { assertJsonString(expected, "membershipUsername") }

  private fun ResultActions.assertJsonString(expected: JSONObject, field: String): ResultActions =
    when {
      !expected.has(field) -> this
      expected.isNull(field) -> andExpect(jsonPath("$.$field").value(nullValue()))
      else -> andExpect(jsonPath("$.$field").value(expected.getString(field)))
    }

  fun ResultActions.expectNoTechnicalSubject(): ResultActions =
    andExpect(status().isOk).andExpect(jsonPath("$.userId").doesNotExist())

  fun ResultActions.expectUnauthorized(): ResultActions =
    andExpect(status().isUnauthorized)

  fun ResultActions.expectInvalidTokenUseForbiddenBody(expected: JSONObject): ResultActions =
    andExpect(status().isForbidden)
      .andExpect(jsonPath("$.code").value(expected.getString("code")))
      .andExpect(jsonPath("$.message").value(expected.getString("message")))

  fun ResultActions.expectUnknownClientForbiddenBody(expected: JSONObject): ResultActions =
    andExpect(status().isForbidden)
      .andExpect(jsonPath("$.code").value(expected.getString("code")))
      .andExpect(jsonPath("$.message").value(expected.getString("message")))
}