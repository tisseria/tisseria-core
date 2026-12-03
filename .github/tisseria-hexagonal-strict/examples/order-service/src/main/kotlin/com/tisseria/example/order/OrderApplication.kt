package com.tisseria.example.order

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
@SpringBootApplication(proxyBeanMethods = false)
class OrderApplication
fun main(args: Array<String>) { runApplication<OrderApplication>(*args) }
