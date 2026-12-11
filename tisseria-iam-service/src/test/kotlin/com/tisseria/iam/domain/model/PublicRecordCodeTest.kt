package com.tisseria.iam.domain.model

import com.tisseria.iam.infra.secondary.id.SecureRandomPublicCodeGenerator
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

class PublicRecordCodeTest {
  @Test
  fun `formats a membership and tenant code as prefix groups of 3-4-3`() {
    assertThat(PublicRecordCode.membership("7K29H3P4WQ")).isEqualTo("M7K2-9H3P-4WQ")
    assertThat(PublicRecordCode.tenant("3NP4WQ7K2H")).isEqualTo("T3NP-4WQ7-K2H")
    assertThat(PublicRecordCode.isMembership("M7K2-9H3P-4WQ")).isTrue()
    assertThat(PublicRecordCode.isTenant("T3NP-4WQ7-K2H")).isTrue()
  }

  @Test
  fun `rejects ambiguous letters and wrong prefixes`() {
    assertThat(PublicRecordCode.isMembership("M7K2-9H3P-4WI")).isFalse()
    assertThat(PublicRecordCode.isMembership("T7K2-9H3P-4WQ")).isFalse()
    assertThat(PublicRecordCode.isTenant("M3NP-4WQ7-K2H")).isFalse()
    assertThatThrownBy { PublicRecordCode.membership("7K29H3P4WI") }.isInstanceOf(IllegalArgumentException::class.java)
  }

  @Test
  fun `encodes a sequence as a stable public code`() {
    assertThat(PublicRecordCode.fromIndex('M', 1)).isEqualTo("M000-0000-001")
    assertThat(PublicRecordCode.fromIndex('T', 32)).isEqualTo("T000-0000-010")
  }

  @Test
  fun `a random generator issues unique codes that match the public pattern`() {
    val codes = SecureRandomPublicCodeGenerator()
    val memberships = (1..2_000).map { codes.nextMembershipId() }.toSet()
    val tenants = (1..2_000).map { codes.nextTenantId() }.toSet()
    assertThat(memberships).hasSize(2_000)
    assertThat(tenants).hasSize(2_000)
    assertThat(memberships).allMatch(PublicRecordCode::isMembership)
    assertThat(tenants).allMatch(PublicRecordCode::isTenant)
  }
}
