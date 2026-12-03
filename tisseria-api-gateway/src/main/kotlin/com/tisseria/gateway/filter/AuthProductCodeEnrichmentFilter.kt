package com.tisseria.gateway.filter

import com.tisseria.gateway.config.GatewayProperties
import com.tisseria.gateway.infra.host.TrustedHostProductResolver
import jakarta.servlet.FilterChain
import jakarta.servlet.ReadListener
import jakarta.servlet.ServletInputStream
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletRequestWrapper
import jakarta.servlet.http.HttpServletResponse
import org.springframework.core.Ordered
import org.springframework.core.annotation.Order
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter
import tools.jackson.databind.ObjectMapper
import tools.jackson.databind.node.ObjectNode
import java.io.ByteArrayInputStream

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
class AuthProductCodeEnrichmentFilter(
  private val properties: GatewayProperties,
  private val hostProductResolver: TrustedHostProductResolver,
  private val objectMapper: ObjectMapper,
) : OncePerRequestFilter() {

  override fun shouldNotFilter(request: HttpServletRequest): Boolean {
    if (properties.hostRouting.baseDomain.isBlank()) {
      return true
    }
    if (request.method != HttpMethod.POST.name()) {
      return true
    }
    val path = request.requestURI.orEmpty()
    return !path.startsWith("/auth/")
  }

  override fun doFilterInternal(
    request: HttpServletRequest,
    response: HttpServletResponse,
    filterChain: FilterChain,
  ) {
    val productId = hostProductResolver.resolve(request.getHeader("Host"))
    if (productId == null) {
      response.sendError(HttpServletResponse.SC_NOT_FOUND, "Unknown host for product routing")
      return
    }
    val originalBytes = request.inputStream.readAllBytes()
    if (originalBytes.isEmpty()) {
      filterChain.doFilter(enrichedRequest(request, """{"productCode":"$productId"}""".toByteArray()), response)
      return
    }
    val contentType = request.contentType.orEmpty()
    if (!contentType.startsWith(MediaType.APPLICATION_JSON_VALUE)) {
      filterChain.doFilter(request, response)
      return
    }
    val node =
      runCatching { objectMapper.readTree(originalBytes) as? ObjectNode }
        .getOrNull()
        ?: run {
          response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Invalid JSON body")
          return
        }
    node.put("productCode", productId)
    val body = objectMapper.writeValueAsBytes(node)
    filterChain.doFilter(enrichedRequest(request, body), response)
  }

  private fun enrichedRequest(request: HttpServletRequest, body: ByteArray): HttpServletRequest =
    object : HttpServletRequestWrapper(request) {
      override fun getInputStream(): ServletInputStream = ByteArrayServletInputStream(body)

      override fun getContentLength(): Int = body.size

      override fun getContentLengthLong(): Long = body.size.toLong()
    }

  private class ByteArrayServletInputStream(
    private val bytes: ByteArray,
  ) : ServletInputStream() {
    private val stream = ByteArrayInputStream(bytes)

    override fun read(): Int = stream.read()

    override fun isFinished(): Boolean = stream.available() == 0

    override fun isReady(): Boolean = true

    override fun setReadListener(listener: ReadListener?) {}
  }
}