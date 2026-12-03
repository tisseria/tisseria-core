package com.tisseria.example.order.config

import org.testcontainers.mongodb.MongoDBContainer
object MongoHarness {
    val container = MongoDBContainer("mongo:8.0.12").apply { start() }
}
