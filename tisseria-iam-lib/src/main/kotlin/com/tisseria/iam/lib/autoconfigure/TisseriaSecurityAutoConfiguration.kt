package com.tisseria.iam.lib.autoconfigure

import com.tisseria.iam.lib.account.GatewayIamAccountClient
import com.tisseria.iam.lib.account.IamAccountClient
import com.tisseria.iam.lib.authz.EffectivePermissionChecker
import com.tisseria.iam.lib.authz.RequireEffectivePermissionsAspect
import com.tisseria.iam.lib.config.TisseriaSecurityProperties
import com.tisseria.iam.lib.jwt.SigningPrivateKeyLoader
import com.tisseria.iam.lib.jwt.TisseriaInternalJwtEncoder
import com.tisseria.iam.lib.jwt.TisseriaJwtDecoderBuilder
import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.EnableAspectJAutoProxy
import org.springframework.security.oauth2.jwt.JwtDecoder

@AutoConfiguration
@EnableAspectJAutoProxy(proxyTargetClass = true)
@EnableConfigurationProperties(TisseriaSecurityProperties::class)
class TisseriaSecurityAutoConfiguration {

  @Bean
  @ConditionalOnProperty(
    prefix = "tisseria.security.account",
    name = ["gateway-base-url"],
  )
  @ConditionalOnMissingBean(IamAccountClient::class)
  fun iamAccountClient(properties: TisseriaSecurityProperties): IamAccountClient =
    GatewayIamAccountClient(properties.account.gatewayBaseUrl)

  @Bean
  @ConditionalOnBean(EffectivePermissionChecker::class)
  fun requireEffectivePermissionsAspect(
    checker: EffectivePermissionChecker,
  ): RequireEffectivePermissionsAspect = RequireEffectivePermissionsAspect(checker)

  @Bean
  @ConditionalOnMissingBean(JwtDecoder::class)
  @ConditionalOnProperty(
    prefix = "tisseria.security.jwt",
    name = ["jwk-set-uri"],
  )
  fun tisseriaJwtDecoder(properties: TisseriaSecurityProperties): JwtDecoder =
    TisseriaJwtDecoderBuilder.build(properties)

  @Bean
  @ConditionalOnProperty(
    prefix = "tisseria.security.jwt.mint",
    name = ["enabled"],
    havingValue = "true",
  )
  @ConditionalOnMissingBean(TisseriaInternalJwtEncoder::class)
  fun tisseriaInternalJwtEncoder(properties: TisseriaSecurityProperties): TisseriaInternalJwtEncoder {
    val mint = properties.jwt.mint
    require(mint.ready()) {
      "tisseria.security.jwt.mint requires issuer-uri and " +
        "signing-private-key-location or signing-private-key-pem"
    }
    val signingPrivateKeyPem =
      SigningPrivateKeyLoader.resolve(mint.signingPrivateKeyPem, mint.signingPrivateKeyLocation)
    return TisseriaInternalJwtEncoder.create(
      issuer = mint.issuerUri,
      signingPrivateKeyPem = signingPrivateKeyPem,
      accessTtlSeconds = mint.accessTtlSeconds,
      keyId = mint.keyId,
    )
  }
}