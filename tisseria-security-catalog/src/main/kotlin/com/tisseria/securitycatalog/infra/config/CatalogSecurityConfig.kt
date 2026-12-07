package com.tisseria.securitycatalog.infra.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.env.Environment
import org.springframework.http.HttpMethod
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.web.SecurityFilterChain

@Configuration
@EnableWebSecurity
class CatalogSecurityConfig {

    @Bean
    fun catalogSecurityFilterChain(
        http: HttpSecurity,
        jwtDecoder: JwtDecoder,
        environment: Environment,
    ): SecurityFilterChain =
        http
            .csrf { it.disable() }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .authorizeHttpRequests { auth ->
                auth.requestMatchers("/actuator/health", "/actuator/info").permitAll()
                if (environment.matchesProfiles("local")) {
                    auth.requestMatchers(HttpMethod.GET, "/api/v1/products/*/permissions").permitAll()
                }
                auth.requestMatchers("/api/v1/**").authenticated().anyRequest().denyAll()
            }
            .oauth2ResourceServer { oauth ->
                oauth.jwt { jwt -> jwt.decoder(jwtDecoder) }
            }
            .build()
}