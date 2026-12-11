package com.tisseria.iam.lib.authz

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory
import org.springframework.security.access.AccessDeniedException
import java.util.concurrent.atomic.AtomicReference

class EffectivePermissionMatchTest {
  @Test
  fun `require all passes every code to the checker with ALL match`() {
    val match = AtomicReference<PermissionMatch>()
    val required = AtomicReference<Set<String>>()
    val checker =
      object : EffectivePermissionChecker {
        override fun assertGranted(
          requiredCodes: Set<String>,
          tenantId: String,
          allowWithoutMembership: Boolean,
          matchMode: PermissionMatch,
        ) {
          required.set(requiredCodes)
          match.set(matchMode)
          check(!allowWithoutMembership && tenantId == "local")
        }
      }
    val proxy = proxied(checker)
    proxy.create("local")
    assertEquals(PermissionMatch.ALL, match.get())
    assertEquals(setOf("roles-create", "catalog-read"), required.get())
  }

  @Test
  fun `require any passes every code to the checker with ANY match`() {
    val match = AtomicReference<PermissionMatch>()
    val required = AtomicReference<Set<String>>()
    val checker =
      object : EffectivePermissionChecker {
        override fun assertGranted(
          requiredCodes: Set<String>,
          tenantId: String,
          allowWithoutMembership: Boolean,
          matchMode: PermissionMatch,
        ) {
          required.set(requiredCodes)
          match.set(matchMode)
        }
      }
    val proxy = proxied(checker)
    proxy.choose("local")
    assertEquals(PermissionMatch.ANY, match.get())
    assertEquals(
      setOf("cross-product-global-grants-manage", "cross-product-tenant-grants-manage"),
      required.get(),
    )
  }

  @Test
  fun `both policies on the same method are rejected`() {
    val proxy = proxied(Checker())
    assertThrows<AccessDeniedException> { proxy.ambiguous("local") }
  }

  private fun proxied(checker: EffectivePermissionChecker): Endpoint {
    val factory = AspectJProxyFactory(Endpoint())
    factory.addAspect(EffectivePermissionsAspect(checker))
    return factory.getProxy()
  }

  private class Checker : EffectivePermissionChecker {
    override fun assertGranted(
      required: Set<String>,
      tenantId: String,
      allowWithoutMembership: Boolean,
      match: PermissionMatch,
    ) {
    }
  }

  open class Endpoint {
    @RequireAllEffectivePermissions("roles-create", "catalog-read")
    open fun create(tenantId: String) {}

    @RequireAnyEffectivePermissions("cross-product-global-grants-manage", "cross-product-tenant-grants-manage")
    open fun choose(tenantId: String) {}

    @RequireAllEffectivePermissions("roles-read")
    @RequireAnyEffectivePermissions("roles-read")
    open fun ambiguous(tenantId: String) {}
  }
}