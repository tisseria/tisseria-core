package com.tisseria.iam.lib.authz

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory
import org.springframework.security.access.AccessDeniedException

class VerifyProductEligibilityTest {
  @Test
  fun `explicit product uses the target policy and never falls back to native permissions`() {
    val (target, proxy) = fixture()
    assertThrows<AccessDeniedException> { proxy.read("tenant", "foreign") }
    assertEquals(0, target.executions)
    proxy.read("tenant", "native")
    assertEquals(1, target.executions)
  }

  @Test
  fun `missing checker and invalid policy never execute the operation`() {
    val (target, proxy) = fixture()
    assertThrows<AccessDeniedException> { proxy.eligibilityOnly("tenant", "native") }
    assertThrows<AccessDeniedException> { proxy.explicitBootstrap("tenant", "native") }
    assertThrows<AccessDeniedException> { proxy.read("tenant", "") }
    assertThrows<AccessDeniedException> { proxy.read("tenant", " native") }
    assertEquals(0, target.executions)

    val (unconfigured, unconfiguredProxy) = fixture(null)
    assertThrows<AccessDeniedException> { unconfiguredProxy.read("tenant", "native") }
    assertEquals(0, unconfigured.executions)
  }

  @Test
  fun `legacy bootstrap continues to use the native check`() {
    val (target, proxy) = fixture()
    proxy.bootstrap("tenant")
    assertEquals(1, target.executions)
  }

  @Test
  fun `create with a request body still binds tenantId`() {
    val seen = mutableListOf<String>()
    val target = Endpoint()
    val factory = AspectJProxyFactory(target)
    factory.addAspect(
      EffectivePermissionsAspect(
        object : EffectivePermissionChecker {
          override fun assertGranted(
            required: Set<String>,
            tenantId: String,
            allowWithoutMembership: Boolean,
            match: PermissionMatch,
          ) {
            seen += tenantId
          }
        },
      ),
    )
    factory.getProxy<Endpoint>().create("tenant-north", "payload")
    assertEquals(listOf("tenant-north"), seen)
    assertEquals(1, target.executions)
  }

  private fun fixture(checker: EffectivePermissionChecker? = Checker()): Pair<Endpoint, Endpoint> {
    val target = Endpoint()
    val factory = AspectJProxyFactory(target)
    factory.addAspect(EffectivePermissionsAspect(checker))
    return target to factory.getProxy<Endpoint>()
  }

  private class Checker : EffectivePermissionChecker {
    override fun assertGranted(required: Set<String>, tenantId: String, allowWithoutMembership: Boolean, match: PermissionMatch) {
      check(allowWithoutMembership)
    }

    override fun assertGrantedForProduct(required: Set<String>, tenantId: String, productId: String, match: PermissionMatch) {
      check(required == setOf("read", "edit") && tenantId == "tenant" && match == PermissionMatch.ANY)
      if (productId != "native") throw AccessDeniedException("Denied target")
    }
  }

  open class Endpoint {
    var executions = 0

    @VerifyProductEligibility("target")
    @RequireAnyEffectivePermissions("read", "edit")
    open fun read(tenantId: String, target: String) { executions++ }

    @VerifyProductEligibility
    open fun eligibilityOnly(tenantId: String, productId: String) { executions++ }

    @VerifyProductEligibility
    @RequireAllEffectivePermissions("create", allowWithoutMembership = true)
    open fun explicitBootstrap(tenantId: String, productId: String) { executions++ }

    @RequireAllEffectivePermissions("create", allowWithoutMembership = true)
    open fun bootstrap(tenantId: String) { executions++ }

    @RequireAllEffectivePermissions("create")
    open fun create(tenantId: String, body: String) { executions++ }
  }
}
