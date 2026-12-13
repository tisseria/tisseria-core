package com.tisseria.iam.infra.primary.exception

import com.tisseria.iam.domain.exception.IamErrorCode
import org.slf4j.LoggerFactory
import org.springframework.boot.web.error.ErrorAttributeOptions
import org.springframework.boot.webmvc.error.DefaultErrorAttributes
import org.springframework.stereotype.Component
import org.springframework.web.context.request.WebRequest

@Component
class IamErrorAttributes : DefaultErrorAttributes() {
  override fun getErrorAttributes(webRequest: WebRequest, options: ErrorAttributeOptions): MutableMap<String, Any> {
    val attributes = linkedMapOf<String, Any>()
    super.getErrorAttributes(webRequest, ErrorAttributeOptions.defaults()).forEach { (key, value) ->
      if (value != null) attributes[key] = value
    }
    val status = attributes["status"] as? Int ?: 500
    if (status < 500) {
      return attributes
    }
    log.error(
      "iam.request.failed code={} status=500 path={}",
      IamErrorCode.UNEXPECTED_ERROR,
      attributes["path"],
      getError(webRequest),
    )
    return IamExceptionAdvice.unexpectedBody().toMutableMap()
  }

  companion object {
    private val log = LoggerFactory.getLogger(IamErrorAttributes::class.java)
  }
}
