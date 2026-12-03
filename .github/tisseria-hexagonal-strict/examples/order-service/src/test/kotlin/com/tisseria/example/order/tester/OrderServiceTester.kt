package com.tisseria.example.order.tester

import com.tisseria.example.order.domain.api.command.CreateOrder
import com.tisseria.example.order.domain.exception.OrderException
import com.tisseria.example.order.testutil.fluent.OrderTesterResult
interface OrderServiceTester {
    fun clear()
    fun create(command: CreateOrder): OrderTesterResult
    fun get(id: String): OrderTesterResult
    fun assertRejected(code: String, action: () -> Unit) {
        try { action() } catch (e: OrderException) { check(e.code == code); return }
        error("Expected rejection: $code")
    }
}
