package com.tisseria.iam.testutil.fluent

import com.tisseria.iam.domain.model.AuthenticatedUser
import org.assertj.core.api.Assertions.assertThat
import org.json.JSONObject

class AuthenticationContextTesterResult internal constructor(private val user: AuthenticatedUser) {

    fun get(): AuthenticatedUser = user

    fun assertMatchesExpected(expected: AuthenticatedUser): AuthenticationContextTesterResult {
        assertThat(user.authenticated).isEqualTo(expected.authenticated)
        assertThat(user.membershipId).isEqualTo(expected.membershipId)
        assertThat(user.preferredUsername).isEqualTo(expected.preferredUsername)
        assertThat(user.email).isEqualTo(expected.email)
        assertThat(user.username).isEqualTo(expected.username)
        assertThat(user.productCode).isEqualTo(expected.productCode)
        assertThat(user.membershipUsername).isEqualTo(expected.membershipUsername)
        assertThat(user.firstName).isEqualTo(expected.firstName)
        assertThat(user.lastName).isEqualTo(expected.lastName)
        return this
    }

    fun assertMatchesJsonDocument(expected: JSONObject): AuthenticationContextTesterResult {
        assertThat(user.authenticated).isEqualTo(expected.getBoolean("authenticated"))
        assertThat(user.productCode).isEqualTo(expected.getString("productCode"))
        assertJsonField(expected, "membershipId", user.membershipId)
        assertJsonField(expected, "preferredUsername", user.preferredUsername)
        assertJsonField(expected, "email", user.email)
        assertJsonField(expected, "username", user.username)
        assertJsonField(expected, "firstName", user.firstName)
        assertJsonField(expected, "lastName", user.lastName)
        assertJsonField(expected, "membershipUsername", user.membershipUsername)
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