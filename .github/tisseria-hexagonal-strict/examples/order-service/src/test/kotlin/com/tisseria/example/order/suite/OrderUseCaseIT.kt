package com.tisseria.example.order.suite

import com.tisseria.example.order.usecase.OrderUseCase
import com.tisseria.example.order.config.MongoHarness
import com.tisseria.example.order.tester.integration.OrderServiceIntegrationTester
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.data.mongodb.core.MongoTemplate
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.web.client.RestClient
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class OrderUseCaseIT: OrderUseCase() {
    @LocalServerPort private var port: Int = 0
    @Autowired private lateinit var mongo: MongoTemplate
    override val tester by lazy { OrderServiceIntegrationTester(RestClient.create("http://localhost:$port"), mongo) }
    companion object {
        @JvmStatic @DynamicPropertySource fun properties(registry: DynamicPropertyRegistry) { registry.add("spring.mongodb.uri") { MongoHarness.container.replicaSetUrl } }
    }
}
