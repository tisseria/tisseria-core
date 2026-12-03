package com.tisseria.iam.testutil.assertion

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
      .andExpect(jsonPath("$.userId").value(expected.getString("userId")))
      .andExpect(jsonPath("$.productCode").value(expected.getString("productCode")))
      .also { assertOptionalString(expected, "preferredUsername") }
      .also { assertOptionalString(expected, "email") }
      .also { assertOptionalString(expected, "username") }

  private fun ResultActions.assertOptionalString(expected: JSONObject, field: String): ResultActions =
    if (expected.has(field) && !expected.isNull(field)) {
      andExpect(jsonPath("$.$field").value(expected.getString(field)))
    } else {
      this
    }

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