package com.tisseria.securitycatalog.testutil.assertion

import org.json.JSONObject
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.ResultActionsDsl
import org.springframework.test.web.servlet.get

object CatalogHttpAssertions {

    fun MockMvc.getProductPermissions(productCode: String): ResultActionsDsl =
        get("/api/v1/products/$productCode/permissions")

    fun ResultActionsDsl.expectPermissionsHttpContract(expected: JSONObject): ResultActionsDsl {
        andExpect {
            status { isOk() }
            jsonPath("$.productCode") { value(expected.getString("productCode")) }
            jsonPath("$.displayName") { value(expected.getString("displayName")) }
            jsonPath("$.catalogVersion") { value(expected.getString("catalogVersion")) }
            jsonPath("$.schemaVersion") { value(expected.getString("schemaVersion")) }
            val permissions = expected.getJSONArray("permissions")
            jsonPath("$.permissions.length()") { value(permissions.length()) }
            for (i in 0 until permissions.length()) {
                val p = permissions.getJSONObject(i)
                val code = p.getString("code")
                jsonPath("$.permissions[?(@.code == '$code')].module") { value(p.getString("module")) }
                jsonPath("$.permissions[?(@.code == '$code')].moduleKey") { value(p.getString("moduleKey")) }
                jsonPath("$.permissions[?(@.code == '$code')].subModule") { value(p.getString("subModule")) }
                jsonPath("$.permissions[?(@.code == '$code')].subModuleKey") { value(p.getString("subModuleKey")) }
                jsonPath("$.permissions[?(@.code == '$code')].label") { value(p.getString("label")) }
                jsonPath("$.permissions[?(@.code == '$code')].action") { value(p.getString("action")) }
                if (p.has("commercialFeature")) {
                    jsonPath("$.permissions[?(@.code == '$code')].commercialFeature") {
                        value(p.getString("commercialFeature"))
                    }
                }
            }
        }
        return this
    }

    fun ResultActionsDsl.expectProductNotFoundHttpBody(expected: JSONObject): ResultActionsDsl {
        andExpect {
            status { isNotFound() }
            jsonPath("$.code") { value(expected.getString("code")) }
            jsonPath("$.message") { value(expected.getString("message")) }
        }
        return this
    }
}