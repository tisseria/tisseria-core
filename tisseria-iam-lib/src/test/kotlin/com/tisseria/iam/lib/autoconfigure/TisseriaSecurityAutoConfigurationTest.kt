package com.tisseria.iam.lib.autoconfigure

import com.tisseria.iam.lib.authz.AttachedAccessContextChecker
import com.tisseria.iam.lib.authz.EffectivePermissionChecker
import com.tisseria.iam.lib.authz.PermissionMatch
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.boot.autoconfigure.AutoConfigurations
import org.springframework.boot.test.context.runner.ApplicationContextRunner

class TisseriaSecurityAutoConfigurationTest {
  private val runner =
    ApplicationContextRunner()
      .withConfiguration(AutoConfigurations.of(TisseriaSecurityAutoConfiguration::class.java))

  @Test
  fun `the attached context checker is the product default`() {
    runner.run { context ->
      assertThat(context).hasSingleBean(EffectivePermissionChecker::class.java)
      assertThat(context.getBean(EffectivePermissionChecker::class.java))
        .isInstanceOf(AttachedAccessContextChecker::class.java)
    }
  }

  @Test
  fun `an application checker replaces the product default`() {
    val application = AllowAll()
    runner.withBean(EffectivePermissionChecker::class.java, { application }).run { context ->
      assertThat(context).hasSingleBean(EffectivePermissionChecker::class.java)
      assertThat(context.getBean(EffectivePermissionChecker::class.java)).isSameAs(application)
    }
  }

  private class AllowAll : EffectivePermissionChecker {
    override fun assertGranted(
      required: Set<String>,
      tenantId: String,
      allowWithoutMembership: Boolean,
      match: PermissionMatch,
    ) {
    }
  }
}
