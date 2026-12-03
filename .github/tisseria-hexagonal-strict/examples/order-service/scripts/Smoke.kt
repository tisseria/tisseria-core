import com.tisseria.example.order.tester.unit.OrderServiceUnitTester
import com.tisseria.example.order.testutil.fixture.OrderFixtures
fun main() { val t=OrderServiceUnitTester(); val c=OrderFixtures.valid(); t.create(c).assertId(c.id); t.get(c.id).assertQuantity(2); t.assertRejected("ORDER_EXISTS") { t.create(c.copy(quantity=9)) }; t.get(c.id).assertQuantity(2); t.clear(); t.assertRejected("INVALID_ORDER") { t.create(c.copy(quantity=0)) }; t.assertRejected("ORDER_NOT_FOUND") { t.get(c.id) }; println("Core smoke checks passed") }
