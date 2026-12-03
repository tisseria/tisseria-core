package com.tisseria.example.order.suite

import com.tisseria.example.order.usecase.OrderUseCase
import com.tisseria.example.order.tester.unit.OrderServiceUnitTester
class OrderUseCaseUT: OrderUseCase() { override val tester = OrderServiceUnitTester() }
