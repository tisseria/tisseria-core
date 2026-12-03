package com.tisseria.example.order.domain.api.command

data class CreateOrder(val id: String, val customerId: String, val quantity: Int)
