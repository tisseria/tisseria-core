package com.tisseria.example.order.domain.spi

import com.tisseria.example.order.domain.spi.model.OrderRecord
interface OrderRepositorySpi {
    /** Atomic insert; false if identifier already exists. */
    fun insert(record: OrderRecord): Boolean
    fun find(id: String): OrderRecord?
}
