package com.tisseria.iam.testutil.fluent

import com.tisseria.iam.domain.model.ProductRole
import org.assertj.core.api.Assertions.assertThat

class ProductRoleTesterResult(
  private val role: ProductRole,
) {
  fun assertCode(code: String): ProductRoleTesterResult {
    assertThat(role.code).isEqualTo(code)
    return this
  }

  fun assertVersion(version: String): ProductRoleTesterResult {
    assertThat(role.catalogVersion).isEqualTo(version)
    return this
  }

  fun assertCommercial(permission: String, feature: String): ProductRoleTesterResult {
    assertThat(role.permissions.single { it.code == permission }.commercialFeature).isEqualTo(feature)
    return this
  }

  fun assertPlain(permission: String): ProductRoleTesterResult {
    assertThat(role.permissions.single { it.code == permission }.commercialFeature).isNull()
    return this
  }

  fun assertPermissions(vararg codes: String): ProductRoleTesterResult {
    assertThat(role.permissions.map { it.code }).containsExactly(*codes)
    return this
  }
}
