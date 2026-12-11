package com.tisseria.securitycatalog.infra.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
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
    ): SecurityFilterChain =
        http
            .csrf { it.disable() }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .authorizeHttpRequests { auth ->
                auth.requestMatchers("/actuator/health", "/actuator/info").permitAll()
                // Published ACL: IAM reads this server-to-server without a user JWT.
                auth.requestMatchers(HttpMethod.GET, "/api/v1/products", "/api/v1/products/*/permissions").permitAll()
                auth.requestMatchers("/api/v1/**").authenticated().anyRequest().denyAll()
            }
            .oauth2ResourceServer { oauth ->
                oauth.jwt { jwt -> jwt.decoder(jwtDecoder) }
            }
            .build()
}