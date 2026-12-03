package com.tisseria.example.order.domain.mapper

import com.tisseria.example.order.domain.model.Order
import com.tisseria.example.order.domain.spi.model.OrderRecord
import com.tisseria.example.order.domain.api.result.OrderResult
object OrderMapper {
    fun record(order: Order) = OrderRecord(order.id, order.customerId, order.quantity)
    fun domain(record: OrderRecord) = Order(record.id, record.customerId, record.quantity)
    fun result(order: Order) = OrderResult(order.id, order.customerId, order.quantity)
}
