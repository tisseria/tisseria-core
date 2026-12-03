package com.tisseria.example.order.infra.primary.converter

import com.tisseria.example.order.domain.api.command.CreateOrder
import com.tisseria.example.order.domain.api.result.OrderResult
import com.tisseria.example.order.generated.model.OrderRequest
import com.tisseria.example.order.generated.model.OrderResponse
class OrderConverter {
    fun command(dto: OrderRequest) = CreateOrder(dto.id, dto.customerId, dto.quantity)
    fun response(result: OrderResult) = OrderResponse(result.id, result.customerId, result.quantity)
}
