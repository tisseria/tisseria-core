package com.tisseria.gateway.config

import org.springframework.boot.web.servlet.FilterRegistrationBean
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.Ordered
import org.springframework.web.cors.CorsConfiguration
import org.springframework.web.cors.CorsConfigurationSource
import org.springframework.web.cors.UrlBasedCorsConfigurationSource
import org.springframework.web.filter.CorsFilter
import org.springframework.web.servlet.config.annotation.CorsRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

@Configuration
class GatewayCorsConfig {

  @Bean
  fun gatewayCorsConfigurationSource(): CorsConfigurationSource =
    UrlBasedCorsConfigurationSource().apply {
      registerCorsConfiguration("/**", gatewayCorsConfiguration())
    }

  @Bean
  fun gatewayCorsFilterRegistration(
    gatewayCorsConfigurationSource: CorsConfigurationSource,
  ): FilterRegistrationBean<CorsFilter> =
    FilterRegistrationBean(CorsFilter(gatewayCorsConfigurationSource)).apply {
      order = Ordered.HIGHEST_PRECEDENCE
      addUrlPatterns("/*")
    }

  @Bean
  fun gatewayWebMvcCorsConfigurer(): WebMvcConfigurer =
    object : WebMvcConfigurer {
      override fun addCorsMappings(registry: CorsRegistry) {
        val config = gatewayCorsConfiguration()
        registry
          .addMapping("/**")
          .allowedOriginPatterns(*config.allowedOriginPatterns!!.toTypedArray())
          .allowedMethods("*")
          .allowedHeaders("*")
          .allowCredentials(true)
          .allowPrivateNetwork(true)
          .maxAge(config.maxAge!!)
      }
    }
}

private fun gatewayCorsConfiguration(): CorsConfiguration =
  CorsConfiguration().apply {
    allowedOriginPatterns =
      listOf(
        "http://localhost:*",
        "http://127.0.0.1:*",
        "http://api.tisseria.com:*",
        "https://api.tisseria.com:*",
      )
    allowedMethods = listOf("*")
    allowedHeaders = listOf("*")
    allowCredentials = true
    allowPrivateNetwork = true
    maxAge = 3600
  }