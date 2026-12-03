package com.tisseria.example.order.infra.config

import com.tisseria.example.order.domain.api.OrderApi
import com.tisseria.example.order.domain.spi.OrderRepositorySpi
import com.tisseria.example.order.domain.validator.OrderValidator
import com.tisseria.example.order.application.workflow.OrderService
import com.tisseria.example.order.infra.secondary.mongo.MongoOrderAdapter
import com.tisseria.example.order.infra.primary.converter.OrderConverter
import org.springframework.context.annotation.*
import org.springframework.data.mongodb.core.MongoTemplate
@Configuration(proxyBeanMethods = false)
class OrderConfig {
    @Bean fun repository(mongo: MongoTemplate): OrderRepositorySpi = MongoOrderAdapter(mongo)
    @Bean fun orderApi(repository: OrderRepositorySpi): OrderApi = OrderService(repository, OrderValidator())
    @Bean fun converter() = OrderConverter()
}
