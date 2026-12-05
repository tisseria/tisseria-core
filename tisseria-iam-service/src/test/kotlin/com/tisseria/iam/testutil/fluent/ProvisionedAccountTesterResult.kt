package com.tisseria.iam.testutil.fluent

import com.tisseria.iam.domain.model.MembershipOrigin
import com.tisseria.iam.domain.model.ProvisionedAccount
import org.assertj.core.api.Assertions.assertThat

class ProvisionedAccountTesterResult internal constructor(private val account: ProvisionedAccount) {
  fun get(): ProvisionedAccount = account

  fun assertOpened(productId: String): ProvisionedAccountTesterResult {
    assertThat(account.productId).isEqualTo(productId)
    assertThat(account.userId).isNotBlank
    assertThat(account.tenantId).isNotBlank
    assertThat(account.membershipId).isNotBlank
    assertThat(account.role).isEqualTo("OWNER")
    assertThat(account.origin).isEqualTo(MembershipOrigin.ACCOUNT_OPENING)
    return this
  }

  fun assertSameAccount(other: ProvisionedAccount): ProvisionedAccountTesterResult {
    assertThat(account.userId).isEqualTo(other.userId)
    assertThat(account.tenantId).isEqualTo(other.tenantId)
    assertThat(account.membershipId).isEqualTo(other.membershipId)
    return this
  }
}
