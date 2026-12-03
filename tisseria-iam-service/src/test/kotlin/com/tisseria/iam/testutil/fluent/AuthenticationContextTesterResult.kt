package com.tisseria.iam.testutil.fluent

import com.tisseria.iam.domain.model.AuthenticatedUser
import org.assertj.core.api.Assertions.assertThat
import org.json.JSONObject

class AuthenticationContextTesterResult internal constructor(private val user: AuthenticatedUser) {

    fun get(): AuthenticatedUser = user

    fun assertMatchesExpected(expected: AuthenticatedUser): AuthenticationContextTesterResult {
        assertThat(user.authenticated).isEqualTo(expected.authenticated)
        assertThat(user.userId).isEqualTo(expected.userId)
        assertThat(user.preferredUsername).isEqualTo(expected.preferredUsername)
        assertThat(user.email).isEqualTo(expected.email)
        assertThat(user.username).isEqualTo(expected.username)
        assertThat(user.productCode).isEqualTo(expected.productCode)
        return this
    }

    fun assertMatchesJsonDocument(expected: JSONObject): AuthenticationContextTesterResult {
        assertThat(user.authenticated).isEqualTo(expected.getBoolean("authenticated"))
        assertThat(user.userId).isEqualTo(expected.getString("userId"))
        assertThat(user.productCode).isEqualTo(expected.getString("productCode"))
        assertJsonField(expected, "preferredUsername", user.preferredUsername)
        assertJsonField(expected, "email", user.email)
        assertJsonField(expected, "username", user.username)
        return this
    }

    private fun assertJsonField(expected: JSONObject, name: String, actual: String?) {
        if (expected.has(name) && !expected.isNull(name)) {
            assertThat(actual).isEqualTo(expected.getString(name))
        } else {
            assertThat(actual).isNull()
        }
    }
}