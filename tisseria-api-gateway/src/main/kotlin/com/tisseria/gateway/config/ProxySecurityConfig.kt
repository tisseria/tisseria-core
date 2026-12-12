package com.tisseria.gateway.config

import jakarta.servlet.DispatcherType
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.security.web.SecurityFilterChain

@Configuration
@EnableWebSecurity
class ProxySecurityConfig {

    @Bean
    fun securityFilterChain(http: HttpSecurity): SecurityFilterChain =
        http
            .authorizeHttpRequests { auth ->
                auth
                    .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                    .requestMatchers(
                        "/.well-known/**",
                        "/auth/**",
                        "/access/**",
                        "/tenants/**",
                        "/provisioning",
                        "/signup",
                        "/v1/**",
                        "/api/**",
                        "/dev/**",
                        "/actuator/**",
                    )
                    .permitAll()
                    .anyRequest()
                    .denyAll()
            }
            .csrf { it.disable() }
            .oauth2ResourceServer { it.disable() }
            .build()
}