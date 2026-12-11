package com.tisseria.iam.infra.security

object ProductGrantPermissions {
  const val GLOBAL_MANAGE = "cross-product-global-grants-manage"
  const val TENANT_MANAGE = "cross-product-tenant-grants-manage"

  val ADMINISTER = setOf(GLOBAL_MANAGE, TENANT_MANAGE)
}