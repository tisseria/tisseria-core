package com.tisseria.iam.domain.model

import com.tisseria.iam.infra.secondary.id.SecureRandomPublicCodeGenerator
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

class PublicRecordCodeTest {
  @Test
  fun `formats a membership as MXX-X-XX and a tenant as TXX-X-XX`() {
    assertThat(PublicRecordCode.membership("7K29H")).isEqualTo("M7K-2-9H")
    assertThat(PublicRecordCode.tenant("7K29H")).isEqualTo("T7K-2-9H")
    assertThat(PublicRecordCode.isMembership("M7K-2-9H")).isTrue()
    assertThat(PublicRecordCode.isMembership("M7K2-9H3P-4WQ")).isFalse()
    assertThat(PublicRecordCode.isTenant("T7K-2-9H")).isTrue()
    assertThat(PublicRecordCode.isTenant("T3NP-4WQ7-K2H")).isFalse()
  }

  @Test
  fun `rejects ambiguous letters and wrong prefixes`() {
    assertThat(PublicRecordCode.isMembership("M7K-2-9I")).isFalse()
    assertThat(PublicRecordCode.isMembership("T7K-2-9H")).isFalse()
    assertThat(PublicRecordCode.isTenant("M7K-2-9H")).isFalse()
    assertThatThrownBy { PublicRecordCode.membership("7K29I") }.isInstanceOf(IllegalArgumentException::class.java)
  }

  @Test
  fun `encodes a sequence as a stable public code`() {
    assertThat(PublicRecordCode.fromIndex('M', 1)).isEqualTo("M00-0-01")
    assertThat(PublicRecordCode.fromIndex('T', 32)).isEqualTo("T00-0-10")
  }

  @Test
  fun `a random generator issues unique codes that match the public pattern`() {
    val codes = SecureRandomPublicCodeGenerator()
    val memberships = (1..2_000).map { codes.nextMembershipId() }.toSet()
    val tenants = (1..2_000).map { codes.nextTenantId() }.toSet()
    assertThat(memberships).hasSize(2_000)
    assertThat(tenants.size).isGreaterThan(1_900)
    assertThat(memberships).allMatch(PublicRecordCode::isMembership)
    assertThat(tenants).allMatch(PublicRecordCode::isTenant)
  }
}
