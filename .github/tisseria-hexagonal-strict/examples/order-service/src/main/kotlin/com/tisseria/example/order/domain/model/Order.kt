package com.tisseria.example.order.domain.model

import com.tisseria.example.order.domain.exception.OrderException
data class Order(val id: String, val customerId: String, val quantity: Int) {
    init { if (id.isBlank() || customerId.isBlank() || quantity <= 0) throw OrderException("INVALID_ORDER") }
}
