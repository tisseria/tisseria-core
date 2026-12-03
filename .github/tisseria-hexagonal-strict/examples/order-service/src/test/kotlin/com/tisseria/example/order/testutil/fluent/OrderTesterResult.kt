package com.tisseria.example.order.testutil.fluent

import com.tisseria.example.order.domain.api.result.OrderResult
class OrderTesterResult(private val result: OrderResult) {
    fun get() = result
    fun assertId(id: String) = apply { check(result.id == id) }
    fun assertCustomer(id: String) = apply { check(result.customerId == id) }
    fun assertQuantity(quantity: Int) = apply { check(result.quantity == quantity) }
}
