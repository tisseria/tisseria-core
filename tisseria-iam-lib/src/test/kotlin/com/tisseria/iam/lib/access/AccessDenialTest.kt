package com.tisseria.iam.lib.access

import com.tisseria.iam.lib.jwt.TisseriaJwtClaimNames
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.security.access.AccessDeniedException
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import java.time.Instant

class AccessDenialTest {

  @AfterEach
  fun clear() = SecurityContextHolder.clearContext()

  @Test
  fun `the advice answers 403 with the reason of the refusal`() {
    val response =
      TisseriaAccessDeniedAdvice().denied(
        AccessDeniedException("Missing effective permission: leases-export"),
        MockHttpServletRequest("GET", "/api/v1/leases/export"),
      )
    assertThat(response.statusCode).isEqualTo(HttpStatus.FORBIDDEN)
    assertThat(response.body)
      .isEqualTo(mapOf("code" to "ACCESS_DENIED", "message" to "Missing effective permission: leases-export"))
  }

  @Test
  fun `the security handler writes the same JSON body`() {
    val response = MockHttpServletResponse()
    TisseriaAccessDeniedHandler().handle(
      MockHttpServletRequest("GET", "/api/v1/collaborators"),
      response,
      AccessDeniedException("Missing tenant context"),
    )
    assertThat(response.status).isEqualTo(403)
    assertThat(response.contentType).startsWith("application/json")
    assertThat(response.contentAsString).isEqualTo("""{"code":"ACCESS_DENIED", "message":"Missing tenant context"}""")
  }

  @Test
  fun `current access reads the tenant and the seat signed by the gateway`() {
    authenticate(tenantId = "TXD-N-3Z")
    val access = CurrentAccess.current()
    assertThat(access.productId).isEqualTo("escalia")
    assertThat(access.tenantId).isEqualTo("TXD-N-3Z")
    assertThat(access.membershipId).isEqualTo("M61W-EW3C-NEJ")
    assertThat(access.subject).isEqualTo("jeanne")
    assertThat(access.accessToken).isEqualTo("internal-token")
    assertThat(access.toString()).doesNotContain("internal-token")
  }

  @Test
  fun `current access without a signed tenant is refused`() {
    authenticate(tenantId = null)
    assertThatThrownBy { CurrentAccess.current() }
      .isInstanceOf(AccessDeniedException::class.java)
      .hasMessage("Missing tenant context")
  }

  private fun authenticate(tenantId: String?) {
    val jwt =
      Jwt.withTokenValue("internal-token")
        .header("alg", "RS256")
        .subject("jeanne")
        .issuedAt(Instant.now())
        .expiresAt(Instant.now().plusSeconds(60))
        .claim(TisseriaJwtClaimNames.PRODUCT_ID, "escalia")
        .claim(TisseriaJwtClaimNames.USER_ID, "M61W-EW3C-NEJ")
        .apply { tenantId?.let { claim(TisseriaJwtClaimNames.TENANT_ID, it) } }
        .build()
    SecurityContextHolder.getContext().authentication = JwtAuthenticationToken(jwt)
  }
}
