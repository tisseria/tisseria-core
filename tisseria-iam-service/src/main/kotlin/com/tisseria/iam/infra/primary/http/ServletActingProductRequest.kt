package com.tisseria.iam.infra.primary.http

import com.tisseria.iam.domain.spi.ActingProductRequestSpi
import org.springframework.stereotype.Component
import org.springframework.web.context.request.RequestContextHolder
import org.springframework.web.context.request.ServletRequestAttributes

@Component
class ServletActingProductRequest : ActingProductRequestSpi {
  override fun requestedProduct(): String? {
    val attributes = RequestContextHolder.getRequestAttributes() as? ServletRequestAttributes ?: return null
    return attributes.request.getHeader(HEADER)?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
  }

  companion object {
    const val HEADER: String = "X-Tisseria-Product"
  }
}
