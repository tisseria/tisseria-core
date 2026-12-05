package com.tisseria.iam.usecase

import com.tisseria.iam.domain.exception.IamErrorCode
import com.tisseria.iam.tester.AccountProvisioningTester
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

abstract class AccountProvisioningUseCase {
  protected abstract val tester: AccountProvisioningTester

  @BeforeEach
  fun reset() = tester.clear()

  @Test
  fun `a machine token opens Marie and the same reference returns the same customer`() {
    tester.givenPrincipal("escalia")
    val opened =
      tester.provision(ESCALIA_MACHINE, SCOPE, "signup-marie", "marie@escalia.example")
        .assertOpened("escalia")
    tester.provision(ESCALIA_MACHINE, SCOPE, "signup-marie", "marie@escalia.example")
      .assertSameAccount(opened.get())
  }

  @Test
  fun `a failed membership is finished on the same reference without a second identity`() {
    tester.givenPrincipal("escalia")
    tester.failNextMembershipSave()
    tester.assertInterrupted(ESCALIA_MACHINE, SCOPE, "signup-marie", "marie@escalia.example")
    val opened =
      tester.provision(ESCALIA_MACHINE, SCOPE, "signup-marie", "marie@escalia.example")
        .assertOpened("escalia")
    tester.provision(ESCALIA_MACHINE, SCOPE, "signup-marie", "marie@escalia.example")
      .assertSameAccount(opened.get())
    tester.assertSingleIdentity()
  }

  @Test
  fun `a human token and a machine token without the provisioning scope are rejected`() {
    tester.givenPrincipal("escalia")
    tester.assertFails(
      ESCALIA_HUMAN,
      SCOPE,
      "signup-marie",
      "marie@escalia.example",
      IamErrorCode.INVALID_CLIENT_TYPE,
    )
    tester.assertFails(
      ESCALIA_MACHINE,
      "tisseria-iam/authentication",
      "signup-marie",
      "marie@escalia.example",
      IamErrorCode.INSUFFICIENT_SCOPE,
    )
  }

  companion object {
    private const val ESCALIA_MACHINE = "escalia-machine-client-01"
    private const val ESCALIA_HUMAN = "escalia-human-client-01"
    private const val SCOPE = "tisseria-iam/provisioning"
  }
}
