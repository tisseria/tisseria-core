package com.tisseria.example.order.domain.api

import com.tisseria.example.order.domain.api.command.CreateOrder
import com.tisseria.example.order.domain.api.result.OrderResult
interface OrderApi { fun create(command: CreateOrder): OrderResult; fun get(id: String): OrderResult }
