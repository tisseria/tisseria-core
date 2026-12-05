package com.tisseria.iam.tester.unit

import com.tisseria.iam.application.workflow.SessionLifecycleService
import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.domain.exception.IamException
import com.tisseria.iam.domain.model.HumanLoginClientConfig
import com.tisseria.iam.domain.model.UserTokenClaims
import com.tisseria.iam.domain.spi.HumanClientProductRegistrySpi
import com.tisseria.iam.domain.spi.HumanLoginClientRegistrySpi
import com.tisseria.iam.domain.spi.MachineClientProductRegistrySpi
import com.tisseria.iam.infra.secondary.inmemory.ScriptedIdentityProvider
import com.tisseria.iam.tester.SessionLifecycleTester
import com.tisseria.iam.testutil.fluent.RefreshTesterResult
import org.assertj.core.api.Assertions.assertThat

class SessionLifecycleUnitTester : SessionLifecycleTester {
  private val identities = ScriptedIdentityProvider()
  private val service =
    SessionLifecycleService(
      humanClients = humans,
      machineClients = machines,
      loginClients = logins,
      identities = identities,
    )

  override fun clear() {
    identities.reset()
  }

  override fun refresh(productCode: String, username: String, refreshToken: String): RefreshTesterResult =
    RefreshTesterResult(service.refresh(productCode, username, refreshToken))

  override fun logout(clientId: String, username: String) {
    service.logout(claims(clientId, username))
  }

  override fun assertRefreshFails(
    productCode: String,
    username: String,
    refreshToken: String,
    expected: IamErrorCode,
  ) {
    val error = runCatching { service.refresh(productCode, username, refreshToken) }.exceptionOrNull()
    assertThat(error).isInstanceOf(IamException::class.java)
    assertThat((error as IamException).code).isEqualTo(expected)
  }

  override fun assertLogoutFails(clientId: String, username: String, expected: IamErrorCode) {
    val error = runCatching { service.logout(claims(clientId, username)) }.exceptionOrNull()
    assertThat(error).isInstanceOf(IamException::class.java)
    assertThat((error as IamException).code).isEqualTo(expected)
  }

  private fun claims(clientId: String, username: String) =
    UserTokenClaims(
      subject = "sub-$username",
      preferredUsername = null,
      email = username,
      username = username,
      tokenUse = "access",
      clientId = clientId,
      scopes = emptyList(),
    )

  companion object {
    private val humans =
      object : HumanClientProductRegistrySpi {
        override fun productCodeForHumanClient(clientId: String): String? =
          if (clientId == "6e2bvc08qgssveafoh8mpgkaqa") "tisseria" else null

        override fun registeredHumanClientIds(): Set<String> = setOf("6e2bvc08qgssveafoh8mpgkaqa")

        override fun humanClientIdForProduct(productCode: String): String? =
          if (productCode == "tisseria") "6e2bvc08qgssveafoh8mpgkaqa" else null
      }
    private val machines =
      object : MachineClientProductRegistrySpi {
        override fun productCodeForMachineClient(clientId: String): String? =
          if (clientId == "2hppfq6s3otnsknahm74e0uric") "tisseria" else null

        override fun machineClientIdForProduct(productCode: String): String? =
          if (productCode == "tisseria") "2hppfq6s3otnsknahm74e0uric" else null

        override fun registeredMachineClientIds(): Set<String> = setOf("2hppfq6s3otnsknahm74e0uric")
      }
    private val logins =
      object : HumanLoginClientRegistrySpi {
        override fun loginClientForProduct(productCode: String): HumanLoginClientConfig? =
          if (productCode == "tisseria") {
            HumanLoginClientConfig("ca-central-1_TestPool", "6e2bvc08qgssveafoh8mpgkaqa", "secret")
          } else {
            null
          }
      }
  }
}
