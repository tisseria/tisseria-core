package com.tisseria.example.order.infra.secondary.mongo

import com.tisseria.example.order.domain.spi.OrderRepositorySpi
import com.tisseria.example.order.domain.spi.model.OrderRecord
import org.springframework.data.mongodb.core.MongoTemplate
import org.springframework.data.mongodb.core.query.Query
import org.springframework.data.mongodb.core.query.Criteria
import org.springframework.dao.DuplicateKeyException
import org.springframework.data.annotation.Id
import org.springframework.data.mongodb.core.mapping.Document
@Document("orders")
data class OrderDocument(@Id val id: String, val customerId: String, val quantity: Int)
class MongoOrderAdapter(private val mongo: MongoTemplate): OrderRepositorySpi {
    override fun insert(record: OrderRecord): Boolean = try {
        mongo.insert(OrderDocument(record.id, record.customerId, record.quantity)); true
    } catch (e: DuplicateKeyException) { false }
    override fun find(id: String) = mongo.findOne(Query.query(Criteria.where("_id").`is`(id)), OrderDocument::class.java)?.let { OrderRecord(it.id, it.customerId, it.quantity) }
}
