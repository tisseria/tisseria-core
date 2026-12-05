package com.tisseria.iam.testutil.fluent

import com.tisseria.iam.domain.model.HumanLoginTokens
import org.assertj.core.api.Assertions.assertThat

class RefreshTesterResult internal constructor(private val tokens: HumanLoginTokens) {
  fun get(): HumanLoginTokens = tokens

  fun assertRenewed(): RefreshTesterResult {
    assertThat(tokens.accessToken).isNotBlank
    assertThat(tokens.accessToken).doesNotContain("refresh:")
    assertThat(tokens.tokenType).isEqualTo("Bearer")
    assertThat(tokens.expiresInSeconds).isEqualTo(3600)
    assertThat(tokens.refreshToken).isNull()
    return this
  }
}
