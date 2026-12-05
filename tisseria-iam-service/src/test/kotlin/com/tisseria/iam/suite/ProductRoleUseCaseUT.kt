package com.tisseria.iam.suite

import com.tisseria.iam.tester.ProductRoleTester
import com.tisseria.iam.tester.unit.ProductRoleUnitTester
import com.tisseria.iam.usecase.ProductRoleUseCase

class ProductRoleUseCaseUT : ProductRoleUseCase() {
  override val tester: ProductRoleTester = ProductRoleUnitTester()
}
