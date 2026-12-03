package com.tisseria.iam.infra.config

import com.tisseria.iam.application.workflow.GatewayInternalService
import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties("tisseria.iam.gateway")
data class GatewayInternalProperties(
  val internalScope: String = GatewayInternalService.DEFAULT_REQUIRED_SCOPE,
)
