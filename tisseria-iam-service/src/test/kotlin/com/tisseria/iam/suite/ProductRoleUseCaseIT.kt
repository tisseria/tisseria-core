package com.tisseria.iam.suite

import com.tisseria.iam.tester.ProductRoleTester
import com.tisseria.iam.tester.integration.ProductRoleIntegrationTester
import com.tisseria.iam.testutil.annotation.IntegrationTest
import com.tisseria.iam.usecase.ProductRoleUseCase
import org.springframework.beans.factory.annotation.Autowired

@IntegrationTest
class ProductRoleUseCaseIT : ProductRoleUseCase() {
  @Autowired
  private lateinit var integrationTester: ProductRoleIntegrationTester

  override val tester: ProductRoleTester
    get() = integrationTester
}
