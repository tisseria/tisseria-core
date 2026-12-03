package com.tisseria.example.order.infra.primary.exception

import com.tisseria.example.order.domain.exception.OrderException
import com.tisseria.example.order.generated.model.OrderError
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
@RestControllerAdvice
class OrderAdvice {
    @ExceptionHandler(OrderException::class)
    fun handle(e: OrderException): ResponseEntity<OrderError> = ResponseEntity.status(when(e.code) { "ORDER_EXISTS" -> 409; "ORDER_NOT_FOUND" -> 404; else -> 400 }).body(OrderError(e.code))
    @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException::class, org.springframework.web.bind.MethodArgumentNotValidException::class)
    fun invalid(): ResponseEntity<OrderError> = ResponseEntity.badRequest().body(OrderError("INVALID_ORDER"))
}
