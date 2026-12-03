package com.tisseria.securitycatalog

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication
class SecurityCatalogApplication

fun main(args: Array<String>) {
    runApplication<SecurityCatalogApplication>(*args)
}