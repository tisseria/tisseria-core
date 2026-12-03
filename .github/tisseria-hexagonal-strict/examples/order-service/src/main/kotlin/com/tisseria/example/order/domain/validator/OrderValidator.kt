package com.tisseria.example.order.domain.validator

import com.tisseria.example.order.domain.api.command.CreateOrder
import com.tisseria.example.order.domain.exception.OrderException
class OrderValidator {
    fun validate(command: CreateOrder) {
        if (command.id.isBlank() || command.customerId.isBlank() || command.quantity <= 0) throw OrderException("INVALID_ORDER")
    }
}
