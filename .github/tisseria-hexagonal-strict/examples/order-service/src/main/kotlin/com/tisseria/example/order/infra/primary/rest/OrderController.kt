package com.tisseria.example.order.infra.primary.rest

import com.tisseria.example.order.domain.api.OrderApi
import com.tisseria.example.order.generated.api.OrdersApi
import com.tisseria.example.order.generated.model.OrderRequest
import com.tisseria.example.order.generated.model.OrderResponse
import com.tisseria.example.order.infra.primary.converter.OrderConverter
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.RestController
@RestController
class OrderController(private val api: OrderApi, private val converter: OrderConverter): OrdersApi {
    override fun createOrder(orderRequest: OrderRequest): ResponseEntity<OrderResponse> = ResponseEntity.status(201).body(converter.response(api.create(converter.command(orderRequest))))
    override fun getOrder(id: String): ResponseEntity<OrderResponse> = ResponseEntity.ok(converter.response(api.get(id)))
}
