package com.tisseria.example.order.infra.secondary.inmemory

import com.tisseria.example.order.domain.spi.OrderRepositorySpi
import com.tisseria.example.order.domain.spi.model.OrderRecord
import java.util.concurrent.ConcurrentHashMap
class InMemoryOrderRepository { val records = ConcurrentHashMap<String, OrderRecord>(); fun clear() = records.clear() }
class InMemoryOrderRepositorySpiImpl(private val store: InMemoryOrderRepository): OrderRepositorySpi {
    override fun insert(record: OrderRecord) = store.records.putIfAbsent(record.id, record) == null
    override fun find(id: String) = store.records[id]
}
