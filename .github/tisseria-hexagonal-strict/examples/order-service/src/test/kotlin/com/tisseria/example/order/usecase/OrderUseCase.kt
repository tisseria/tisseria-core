package com.tisseria.example.order.usecase

import com.tisseria.example.order.tester.OrderServiceTester
import com.tisseria.example.order.testutil.fixture.OrderFixtures
import org.junit.jupiter.api.*
abstract class OrderUseCase {
    protected abstract val tester: OrderServiceTester
    @BeforeEach fun reset() = tester.clear()
    @Test fun createsAndReads() { val c = OrderFixtures.valid(); tester.create(c).assertId(c.id); tester.get(c.id).assertCustomer(c.customerId).assertQuantity(c.quantity) }
    @Test fun rejectsInvalid() { val c = OrderFixtures.valid().copy(quantity = 0); tester.assertRejected("INVALID_ORDER") { tester.create(c) }; tester.assertRejected("ORDER_NOT_FOUND") { tester.get(c.id) } }
    @Test fun rejectsDuplicateWithoutOverwrite() { val c = OrderFixtures.valid(); tester.create(c); tester.assertRejected("ORDER_EXISTS") { tester.create(c.copy(quantity = 9)) }; tester.get(c.id).assertQuantity(2) }
    @Test fun rejectsUnknown() { tester.assertRejected("ORDER_NOT_FOUND") { tester.get("unknown") } }
}
