package com.tisseria.example.order.tester.unit

import com.tisseria.example.order.tester.OrderServiceTester
import com.tisseria.example.order.domain.api.command.CreateOrder
import com.tisseria.example.order.application.workflow.OrderService
import com.tisseria.example.order.domain.validator.OrderValidator
import com.tisseria.example.order.infra.secondary.inmemory.*
import com.tisseria.example.order.testutil.fluent.OrderTesterResult
class OrderServiceUnitTester: OrderServiceTester {
    private val store = InMemoryOrderRepository()
    private val api = OrderService(InMemoryOrderRepositorySpiImpl(store), OrderValidator())
    override fun clear() = store.clear()
    override fun create(command: CreateOrder) = OrderTesterResult(api.create(command))
    override fun get(id: String) = OrderTesterResult(api.get(id))
}
