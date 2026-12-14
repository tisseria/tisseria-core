package com.tisseria.iam.lib.authz

import com.tisseria.iam.lib.jwt.TisseriaJwtClaimNames
import jakarta.servlet.http.HttpServletRequest
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.web.context.request.RequestContextHolder
import org.springframework.web.context.request.ServletRequestAttributes
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class AttachedAccessContextCheckerTest {
  private val clock = MutableClock(Instant.parse("2026-12-11T00:00:00Z"))
  private val cache = AttachedAccessContextCache(clock)
  private val checker = AttachedAccessContextChecker(cache)

  @AfterEach
  fun clearRequest() {
    SecurityContextHolder.clearContext()
    RequestContextHolder.resetRequestAttributes()
  }

  @Test
  fun `require all reads the attached context and reuses it until validUntil`() {
    authenticate()
    attach(context(permissions = listOf("catalog-read", "roles-create"), validUntil = "2026-12-11T00:05:00Z"))
    val proxy = proxied(checker)

    proxy.create("local")

    RequestContextHolder.resetRequestAttributes()
    proxy.create("local")

    clock.instant = Instant.parse("2026-12-11T00:05:00Z")
    assertThatThrownBy { proxy.create("local") }
      .isInstanceOf(AccessDeniedException::class.java)
      .hasMessage("Missing access context")
  }

  @Test
  fun `a newer attached line replaces the copy`() {
    authenticate()
    attach(context(permissions = listOf("catalog-read"), validUntil = "2026-12-11T00:05:00Z"))
    checker.assertGranted(setOf("catalog-read"), "local", false, PermissionMatch.ALL)

    attach(context(permissions = listOf("roles-create"), validUntil = "2026-12-11T00:06:00Z"))
    checker.assertGranted(setOf("roles-create"), "local", false, PermissionMatch.ALL)
    assertThatThrownBy { checker.assertGranted(setOf("catalog-read"), "local", false, PermissionMatch.ALL) }
      .isInstanceOf(AccessDeniedException::class.java)
      .hasMessage("Missing effective permission: catalog-read")
  }

  @Test
  fun `the signed tenant is used when the method has no tenantId argument`() {
    authenticate(tenantId = "local")
    attach(context(permissions = listOf("roles-create", "catalog-read"), validUntil = "2026-12-11T00:05:00Z"))

    proxied(checker).createWithBody(mapOf("username" to "jean"), MockHttpServletRequest())
  }

  @Test
  fun `a tenantId argument must match the signed tenant`() {
    authenticate(tenantId = "local")
    attach(context(permissions = listOf("roles-create", "catalog-read"), validUntil = "2026-12-11T00:05:00Z"))

    assertThatThrownBy { proxied(checker).create("other") }
      .isInstanceOf(AccessDeniedException::class.java)
      .hasMessage("Tenant does not match token")
  }

  @Test
  fun `an attached context for another tenant than the signed one is refused`() {
    authenticate(tenantId = "local")
    attach(context(tenantId = "other", permissions = listOf("catalog-read"), validUntil = "2026-12-11T00:05:00Z"))

    assertThatThrownBy { checker.assertGranted(setOf("catalog-read"), "local", false, PermissionMatch.ALL) }
      .isInstanceOf(AccessDeniedException::class.java)
      .hasMessage("Access context does not match token")
  }

  @Test
  fun `without a signed or named tenant the call is refused`() {
    authenticate()
    attach(context(permissions = listOf("roles-create", "catalog-read"), validUntil = "2026-12-11T00:05:00Z"))

    assertThatThrownBy { proxied(checker).createWithBody(emptyMap(), MockHttpServletRequest()) }
      .isInstanceOf(AccessDeniedException::class.java)
      .hasMessage("Missing tenant context")
  }

  @Test
  fun `an older attached line leaves the current copy in place`() {
    authenticate()
    attach(context(permissions = listOf("roles-create"), validUntil = "2026-12-11T00:06:00Z"))
    checker.assertGranted(setOf("roles-create"), "local", false, PermissionMatch.ALL)

    attach(context(permissions = listOf("catalog-read"), validUntil = "2026-12-11T00:05:00Z"))
    checker.assertGranted(setOf("roles-create"), "local", false, PermissionMatch.ALL)
  }

  @Test
  fun `require any accepts a single matching permission`() {
    authenticate()
    attach(context(permissions = listOf("catalog-read"), validUntil = "2026-12-11T00:05:00Z"))
    checker.assertGranted(setOf("roles-create", "catalog-read"), "local", false, PermissionMatch.ANY)
  }

  @Test
  fun `a context for another tenant is not used`() {
    authenticate()
    attach(context(tenantId = "other", permissions = listOf("catalog-read"), validUntil = "2026-12-11T00:05:00Z"))
    assertThatThrownBy { checker.assertGranted(setOf("catalog-read"), "local", false, PermissionMatch.ALL) }
      .isInstanceOf(AccessDeniedException::class.java)
      .hasMessage("Missing access context")
  }

  @Test
  fun `a context for another product is ignored`() {
    authenticate()
    attach(
      context(
        productId = "tisseria",
        permissions = listOf("catalog-read"),
        validUntil = "2026-12-11T00:05:00Z",
      ),
    )
    assertThatThrownBy { checker.assertGranted(setOf("catalog-read"), "local", false, PermissionMatch.ALL) }
      .isInstanceOf(AccessDeniedException::class.java)
      .hasMessage("Missing access context")
  }

  @Test
  fun `a machine token is rejected`() {
    authenticate(callerType = "M2M")
    attach(context(permissions = listOf("catalog-read"), validUntil = "2026-12-11T00:05:00Z"))
    assertThatThrownBy { checker.assertGranted(setOf("catalog-read"), "local", false, PermissionMatch.ALL) }
      .isInstanceOf(AccessDeniedException::class.java)
      .hasMessage("Missing access context")
  }

  @Test
  fun `missing membership is allowed only when the policy says so`() {
    authenticate()
    checker.assertGranted(setOf("catalog-read"), "local", true, PermissionMatch.ALL)
    assertThatThrownBy { checker.assertGranted(setOf("catalog-read"), "local", false, PermissionMatch.ALL) }
      .isInstanceOf(AccessDeniedException::class.java)
      .hasMessage("Missing access context")
  }

  private fun proxied(checker: EffectivePermissionChecker): Endpoint {
    val factory = AspectJProxyFactory(Endpoint())
    factory.addAspect(EffectivePermissionsAspect(checker))
    return factory.getProxy()
  }

  private fun authenticate(callerType: String = "H2M", tenantId: String? = null) {
    val now = clock.instant
    val jwt =
      Jwt.withTokenValue("internal")
        .header("alg", "none")
        .subject("subject-1")
        .issuedAt(now)
        .expiresAt(now.plusSeconds(900))
        .claim(TisseriaJwtClaimNames.PRODUCT_ID, "escalia")
        .claim(TisseriaJwtClaimNames.CALLER_TYPE, callerType)
        .apply { if (tenantId != null) claim(TisseriaJwtClaimNames.TENANT_ID, tenantId) }
        .build()
    SecurityContextHolder.getContext().authentication = JwtAuthenticationToken(jwt)
  }

  private fun attach(json: String) {
    val request = MockHttpServletRequest()
    request.addHeader(AttachedAccessContextChecker.HEADER, json)
    RequestContextHolder.setRequestAttributes(ServletRequestAttributes(request))
  }

  private fun context(
    productId: String = "escalia",
    tenantId: String = "local",
    permissions: List<String>,
    validUntil: String,
  ): String =
    """{"productId":"$productId","tenantId":"$tenantId","membershipId":"mem-1","roles":["OWNER"],"effectivePermissions":[${permissions.joinToString(",") { "\"$it\"" }}],"restrictedPermissions":[],"validUntil":"$validUntil"}"""

  open class Endpoint {
    @RequireAllEffectivePermissions("roles-create", "catalog-read")
    open fun create(tenantId: String) {
    }

    @RequireAllEffectivePermissions("roles-create", "catalog-read")
    open fun createWithBody(body: Map<String, Any?>, request: HttpServletRequest) {
    }
  }

  private class MutableClock(var instant: Instant) : Clock() {
    override fun getZone() = ZoneOffset.UTC

    override fun withZone(zone: java.time.ZoneId): Clock = this

    override fun instant(): Instant = instant
  }
}
