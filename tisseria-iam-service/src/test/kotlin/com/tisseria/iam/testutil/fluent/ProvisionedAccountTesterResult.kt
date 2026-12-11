package com.tisseria.iam.testutil.fluent

import com.tisseria.iam.domain.model.MembershipOrigin
import com.tisseria.iam.domain.model.ProvisionedAccount
import com.tisseria.iam.domain.model.PublicRecordCode
import org.assertj.core.api.Assertions.assertThat

class ProvisionedAccountTesterResult internal constructor(private val account: ProvisionedAccount) {
  fun get(): ProvisionedAccount = account

  fun assertOpened(productId: String): ProvisionedAccountTesterResult {
    assertThat(account.productId).isEqualTo(productId)
    assertThat(PublicRecordCode.isTenant(account.tenantId)).isTrue()
    assertThat(PublicRecordCode.isMembership(account.membershipId)).isTrue()
    assertThat(account.subject).isNotBlank
    assertThat(account.role).isEqualTo("OWNER")
    assertThat(account.origin).isEqualTo(MembershipOrigin.ACCOUNT_OPENING)
    return this
  }

  fun assertSameAccount(other: ProvisionedAccount): ProvisionedAccountTesterResult {
    assertThat(account.tenantId).isEqualTo(other.tenantId)
    assertThat(account.membershipId).isEqualTo(other.membershipId)
    assertThat(account.subject).isEqualTo(other.subject)
    return this
  }
}