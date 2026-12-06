package com.tisseria.iam.infra.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties("tisseria.iam.local.effective-access")
data class LocalEffectiveAccessProperties(
  val demoTenantId: String = "local",
  val demoRole: String = "BACKOFFICE_DEMO",
) {
  val demoPermissions: List<String> =
    listOf(
      "products-manage",
      "memberships-read",
      "memberships-create",
      "memberships-suspend",
      "memberships-activate",
      "memberships-remove",
      "membership-roles-edit",
      "roles-read",
      "roles-create",
      "roles-edit",
    )
}