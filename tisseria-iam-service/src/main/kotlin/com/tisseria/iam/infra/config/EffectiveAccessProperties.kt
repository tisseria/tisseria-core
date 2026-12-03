package com.tisseria.iam.infra.config

import com.tisseria.iam.application.workflow.ResolveEffectiveAccessService
import java.time.Duration
import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties("tisseria.iam.effective-access")
data class EffectiveAccessProperties(
  val defaultTtl: Duration = ResolveEffectiveAccessService.DEFAULT_TTL,
  val requiredMachineScope: String = ResolveEffectiveAccessService.DEFAULT_MACHINE_SCOPE,
)
