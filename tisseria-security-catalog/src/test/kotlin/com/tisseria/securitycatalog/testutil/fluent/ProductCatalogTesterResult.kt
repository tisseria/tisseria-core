package com.tisseria.securitycatalog.testutil.fluent

import com.tisseria.securitycatalog.domain.api.result.ProductPermissionsResult
import com.tisseria.securitycatalog.domain.model.PermissionEntry
import org.assertj.core.api.Assertions.assertThat
import org.json.JSONObject

class ProductCatalogTesterResult internal constructor(private val result: ProductPermissionsResult) {

    fun get(): ProductPermissionsResult = result

    fun assertMatchesExpected(expected: ProductPermissionsResult): ProductCatalogTesterResult {
        assertThat(result.productCode).isEqualTo(expected.productCode)
        assertThat(result.displayName).isEqualTo(expected.displayName)
        assertThat(result.catalogVersion).isEqualTo(expected.catalogVersion)
        assertThat(result.schemaVersion).isEqualTo(expected.schemaVersion)
        assertThat(result.permissions).containsExactlyElementsOf(expected.permissions)
        return this
    }

    fun assertMatchesJsonDocument(expected: JSONObject): ProductCatalogTesterResult {
        assertThat(result.productCode).isEqualTo(expected.getString("productCode"))
        assertThat(result.displayName).isEqualTo(expected.getString("displayName"))
        assertThat(result.catalogVersion).isEqualTo(expected.getString("catalogVersion"))
        assertThat(result.schemaVersion).isEqualTo(expected.getString("schemaVersion"))
        val expectedPermissions = expected.getJSONArray("permissions")
        assertThat(result.permissions).hasSize(expectedPermissions.length())
        for (i in 0 until expectedPermissions.length()) {
            val o = expectedPermissions.getJSONObject(i)
            val code = o.getString("code")
            val actual = result.permissions.single { it.code == code }
            assertPermissionEntry(actual, o)
        }
        return this
    }

    private fun assertPermissionEntry(actual: PermissionEntry, expected: JSONObject) {
        assertThat(actual.module).isEqualTo(expected.getString("module"))
        assertThat(actual.moduleKey).isEqualTo(expected.getString("moduleKey"))
        assertThat(actual.subModule).isEqualTo(expected.getString("subModule"))
        assertThat(actual.subModuleKey).isEqualTo(expected.getString("subModuleKey"))
        assertThat(actual.label).isEqualTo(expected.getString("label"))
        assertThat(actual.action).isEqualTo(expected.getString("action"))
        if (expected.has("commercialFeature")) {
            assertThat(actual.commercialFeature).isEqualTo(expected.getString("commercialFeature"))
        } else {
            assertThat(actual.commercialFeature).isNull()
        }
    }
}