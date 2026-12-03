package com.tisseria.example.order.application.workflow

import com.tisseria.example.order.domain.api.OrderApi
import com.tisseria.example.order.domain.api.command.CreateOrder
import com.tisseria.example.order.domain.exception.OrderException
import com.tisseria.example.order.domain.mapper.OrderMapper
import com.tisseria.example.order.domain.model.Order
import com.tisseria.example.order.domain.spi.OrderRepositorySpi
import com.tisseria.example.order.domain.validator.OrderValidator
class OrderService(private val repository: OrderRepositorySpi, private val validator: OrderValidator): OrderApi {
    override fun create(command: CreateOrder) = with(command) {
        validator.validate(this)
        val order = Order(id, customerId, quantity)
        if (!repository.insert(OrderMapper.record(order))) throw OrderException("ORDER_EXISTS")
        OrderMapper.result(order)
    }
    override fun get(id: String) = OrderMapper.result(OrderMapper.domain(repository.find(id) ?: throw OrderException("ORDER_NOT_FOUND")))
}
