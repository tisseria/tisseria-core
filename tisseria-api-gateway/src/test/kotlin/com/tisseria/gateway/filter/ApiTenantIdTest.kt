package com.tisseria.gateway.filter

import com.tisseria.gateway.infra.jwt.apiTenantId
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class ApiTenantIdTest {

  @Test
  fun `reads the tenant from the collaborator path`() {
    assertThat(apiTenantId("/api/v1/tenants/TFY-A-9G/collaborators")).isEqualTo("TFY-A-9G")
  }

  @Test
  fun `ignores a path that is not a tenant route`() {
    assertThat(apiTenantId("/api/v1/products/escalia/permissions")).isNull()
    assertThat(apiTenantId(null)).isNull()
  }

  @Test
  fun `reads the tenant from the public tenant path`() {
    assertThat(apiTenantId("/tenants/TFY-A-9G/collaborators")).isEqualTo("TFY-A-9G")
  }
}
