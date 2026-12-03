package com.tisseria.iam.config

import com.tisseria.iam.infra.secondary.inmemory.ScriptedIdentityProvider
import com.tisseria.iam.testutil.MutableClock
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary

@TestConfiguration
class AuthenticationFixtureConfiguration {
  @Bean
  @Primary
  fun mutableClock(): MutableClock = MutableClock(MutableClock.START)

  @Bean
  @Primary
  fun scriptedIdentityProvider(): ScriptedIdentityProvider = ScriptedIdentityProvider().also { it.reset() }
}
