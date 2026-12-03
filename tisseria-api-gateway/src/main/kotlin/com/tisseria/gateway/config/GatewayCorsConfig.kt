package com.tisseria.gateway.config

import jakarta.servlet.Filter
import jakarta.servlet.FilterChain
import jakarta.servlet.ServletRequest
import jakarta.servlet.ServletResponse
import jakarta.servlet.http.HttpServletResponse
import jakarta.servlet.http.HttpServletResponseWrapper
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
  fun gatewayCorsConfigurationSource(): CorsConfigurationSource {
    val config =
      CorsConfiguration().apply {
        allowedOriginPatterns =
          listOf(
            "http://localhost:*",
            "http://127.0.0.1:*",
            "http://api.tisseria.com:*",
            "https://api.tisseria.com:*",
          )
        allowedMethods = listOf("GET", "POST", "OPTIONS")
        allowedHeaders = listOf("Authorization", "Content-Type", "Accept")
        allowCredentials = true
        maxAge = 3600
      }
    return UrlBasedCorsConfigurationSource().apply {
      registerCorsConfiguration("/**", config)
    }
  }

  @Bean
  fun gatewayCorsFilterRegistration(
    gatewayCorsConfigurationSource: CorsConfigurationSource,
  ): FilterRegistrationBean<CorsFilter> =
    FilterRegistrationBean(CorsFilter(gatewayCorsConfigurationSource)).apply {
      order = Ordered.HIGHEST_PRECEDENCE
      addUrlPatterns("/*")
    }

  /** Évite les doubles en-têtes CORS quand la gateway proxifie l'IAM (qui a aussi CORS). */
  @Bean
  fun stripUpstreamCorsHeadersFilterRegistration(): FilterRegistrationBean<Filter> =
    FilterRegistrationBean(
      Filter { request: ServletRequest, response: ServletResponse, chain: FilterChain ->
        val httpResponse = response as HttpServletResponse
        val wrapped =
          object : HttpServletResponseWrapper(httpResponse) {
            private fun isCorsHeader(name: String): Boolean = name.startsWith("Access-Control-", ignoreCase = true)

            override fun setHeader(name: String, value: String?) {
              if (!isCorsHeader(name)) {
                super.setHeader(name, value)
              }
            }

            override fun addHeader(name: String, value: String?) {
              if (!isCorsHeader(name)) {
                super.addHeader(name, value)
              }
            }
          }
        chain.doFilter(request, wrapped)
      },
    ).apply {
      order = Ordered.HIGHEST_PRECEDENCE + 10
      addUrlPatterns("/auth/*", "/access/*")
    }

  @Bean
  fun gatewayWebMvcCorsConfigurer(): WebMvcConfigurer =
    object : WebMvcConfigurer {
      override fun addCorsMappings(registry: CorsRegistry) {
        registry
          .addMapping("/**")
          .allowedOriginPatterns(
            "http://localhost:*",
            "http://127.0.0.1:*",
            "http://api.tisseria.com:*",
            "https://api.tisseria.com:*",
          )
          .allowedMethods("GET", "POST", "OPTIONS")
          .allowedHeaders("Authorization", "Content-Type", "Accept")
          .allowCredentials(true)
          .maxAge(3600)
      }
    }
}