package com.tisseria.example.order.tester.integration

import com.tisseria.example.order.tester.OrderServiceTester
import com.tisseria.example.order.domain.api.command.CreateOrder
import com.tisseria.example.order.domain.api.result.OrderResult
import com.tisseria.example.order.domain.exception.OrderException
import com.tisseria.example.order.testutil.fluent.OrderTesterResult
import com.tisseria.example.order.generated.model.*
import org.springframework.data.mongodb.core.MongoTemplate
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientResponseException
class OrderServiceIntegrationTester(private val http: RestClient, private val mongo: MongoTemplate): OrderServiceTester {
    override fun clear() { mongo.getCollection("orders").deleteMany(org.bson.Document()) }
    private fun execute(expected: Int, call: () -> org.springframework.http.ResponseEntity<OrderResponse>): OrderTesterResult {
        val response = try { call() } catch(e: RestClientResponseException) {
            val error = e.getResponseBodyAs(OrderError::class.java) ?: throw e
            val status = when(error.code) { "INVALID_ORDER" -> 400; "ORDER_EXISTS" -> 409; "ORDER_NOT_FOUND" -> 404; else -> throw e }
            check(e.statusCode.value() == status); throw OrderException(error.code)
        }
        check(response.statusCode.value() == expected)
        val body = requireNotNull(response.body)
        return OrderTesterResult(OrderResult(body.id, body.customerId, body.quantity))
    }
    override fun create(command: CreateOrder) = execute(201) { http.post().uri("/orders").body(OrderRequest(command.id, command.customerId, command.quantity)).retrieve().toEntity(OrderResponse::class.java) }
    override fun get(id: String) = execute(200) { http.get().uri("/orders/{id}", id).retrieve().toEntity(OrderResponse::class.java) }
}
