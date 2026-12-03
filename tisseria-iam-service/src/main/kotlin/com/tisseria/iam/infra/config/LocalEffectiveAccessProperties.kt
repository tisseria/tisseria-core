package com.tisseria.iam.infra.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties("tisseria.iam.local.effective-access")
data class LocalEffectiveAccessProperties(
  val demoTenantId: String = "local",
  val demoRole: String = "BACKOFFICE_DEMO",
) {
  val demoPermissions: List<String> =
    listOf(
      "workspace.view",
      "workspace.admin",
      "catalog.permissions.read",
    )
}