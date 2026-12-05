package com.tisseria.iam.infra.config

import com.tisseria.iam.application.workflow.AccountAccessGuard
import com.tisseria.iam.infra.security.CognitoJwtAuthenticationConverter
import com.tisseria.iam.infra.security.RevokedSessionFilter
import org.springframework.boot.web.servlet.FilterRegistrationBean
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter
import org.springframework.security.web.SecurityFilterChain
import org.springframework.web.cors.CorsConfiguration
import org.springframework.web.cors.CorsConfigurationSource
import org.springframework.web.cors.UrlBasedCorsConfigurationSource

@Configuration
@EnableWebSecurity
class IamSecurityConfig {

    @Bean
    fun revokedSessionFilter(accessGuard: AccountAccessGuard): RevokedSessionFilter =
      RevokedSessionFilter(accessGuard)

    @Bean
    fun revokedSessionFilterRegistration(filter: RevokedSessionFilter): FilterRegistrationBean<RevokedSessionFilter> =
      FilterRegistrationBean(filter).apply { isEnabled = false }

    @Bean
    fun iamSecurityFilterChain(
        http: HttpSecurity,
        jwtAuthenticationConverter: CognitoJwtAuthenticationConverter,
        revokedSessionFilter: RevokedSessionFilter,
    ): SecurityFilterChain =
        http
            .csrf { it.disable() }
            .cors { it.configurationSource(iamCorsConfigurationSource()) }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .authorizeHttpRequests { auth ->
                auth
                    .requestMatchers("/actuator/health", "/actuator/info").permitAll()
                    .requestMatchers(
                      "/api/v1/auth/login",
                      "/api/v1/auth/login/challenges/*/respond",
                      "/api/v1/auth/password/forgot",
                      "/api/v1/auth/password/confirm",
                      "/api/v1/auth/refresh",
                      "/api/v1/auth/m2m/token",
                    ).permitAll()
                    .requestMatchers(
                      "/api/v1/auth/me",
                      "/api/v1/auth/m2m/context",
                      "/api/v1/auth/mfa/totp/enroll",
                      "/api/v1/auth/mfa/totp/verify",
                      "/api/v1/auth/logout",
                      "/api/v1/auth/security/compromise",
                      "/api/v1/access/context/me/*",
                      "/api/v1/access/context/users/*/*",
                      "/api/v1/tenants/*/memberships",
                      "/api/v1/tenants/*/memberships/**",
                      "/api/v1/tenants/*/roles",
                      "/api/v1/tenants/*/roles/**",
                      "/api/v1/provisioning",
                      "/internal/v1/clients",
                      "/internal/v1/identities/resolve",
                      "/internal/v1/revocations/check",
                    ).authenticated()
                    .anyRequest().denyAll()
            }
            .oauth2ResourceServer { oauth ->
                oauth.jwt { jwt -> jwt.jwtAuthenticationConverter(jwtAuthenticationConverter) }
            }
            .addFilterAfter(revokedSessionFilter, BearerTokenAuthenticationFilter::class.java)
            .build()

    @Bean
    fun iamCorsConfigurationSource(): CorsConfigurationSource {
        val config = CorsConfiguration().apply {
            allowedOriginPatterns = listOf("http://localhost:*", "http://127.0.0.1:*")
            allowedMethods = listOf("GET", "POST", "OPTIONS")
            allowedHeaders = listOf("Authorization", "Content-Type", "Accept")
            allowCredentials = true
            maxAge = 3600
        }
        return UrlBasedCorsConfigurationSource().apply {
            registerCorsConfiguration("/**", config)
        }
    }
}