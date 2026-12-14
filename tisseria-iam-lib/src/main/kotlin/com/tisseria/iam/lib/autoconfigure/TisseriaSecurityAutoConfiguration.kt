package com.tisseria.iam.lib.autoconfigure

import com.tisseria.iam.lib.account.GatewayIamAccountClient
import com.tisseria.iam.lib.account.IamAccountClient
import com.tisseria.iam.lib.authz.AttachedAccessContextCache
import com.tisseria.iam.lib.authz.AttachedAccessContextChecker
import com.tisseria.iam.lib.authz.EffectivePermissionChecker
import com.tisseria.iam.lib.authz.EffectivePermissionsAspect
import com.tisseria.iam.lib.config.TisseriaSecurityProperties
import com.tisseria.iam.lib.jwt.SigningPrivateKeyLoader
import com.tisseria.iam.lib.jwt.TisseriaInternalJwtEncoder
import com.tisseria.iam.lib.jwt.TisseriaJwtDecoderBuilder
import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.EnableAspectJAutoProxy
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.web.client.RestClient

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
  fun iamAccountClient(
    properties: TisseriaSecurityProperties,
    restClientBuilder: RestClient.Builder,
  ): IamAccountClient =
    GatewayIamAccountClient(properties.account.gatewayBaseUrl, restClientBuilder)

  @Bean
  @ConditionalOnMissingBean(EffectivePermissionChecker::class)
  fun attachedAccessContextChecker(): AttachedAccessContextChecker =
    AttachedAccessContextChecker(AttachedAccessContextCache())

  @Bean
  fun effectivePermissionsAspect(
    checker: EffectivePermissionChecker?,
  ): EffectivePermissionsAspect = EffectivePermissionsAspect(checker)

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
        "signing-private-key-base64, signing-private-key-pem, or signing-private-key-location"
    }
    val signingPrivateKeyPem =
      SigningPrivateKeyLoader.resolve(
        pem = mint.signingPrivateKeyPem,
        base64Pkcs8 = mint.signingPrivateKeyBase64,
        location = mint.signingPrivateKeyLocation,
      )
    return TisseriaInternalJwtEncoder.create(
      issuer = mint.issuerUri,
      signingPrivateKeyPem = signingPrivateKeyPem,
      accessTtlSeconds = mint.accessTtlSeconds,
      keyId = mint.keyId,
    )
  }
}