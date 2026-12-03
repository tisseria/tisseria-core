package com.tisseria.example.order.testutil.fixture

import com.tisseria.example.order.domain.api.command.CreateOrder
object OrderFixtures { fun valid() = CreateOrder("order-1", "customer-1", 2) }
