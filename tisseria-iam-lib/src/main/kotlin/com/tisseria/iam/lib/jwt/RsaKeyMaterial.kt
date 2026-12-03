package com.tisseria.iam.lib.jwt

import com.nimbusds.jose.jwk.JWK
import com.nimbusds.jose.jwk.JWKSet
import com.nimbusds.jose.jwk.RSAKey

object RsaKeyMaterial {
  fun rsaKeyFromPrivatePem(
    privateKeyPem: String,
    keyId: String,
  ): RSAKey {
    val parsed = JWK.parseFromPEMEncodedObjects(privateKeyPem.trim()) as RSAKey
    return RSAKey.Builder(parsed).keyID(keyId).build()
  }

  fun publicJwkSet(privateKeyPem: String, keyId: String): JWKSet =
    JWKSet(rsaKeyFromPrivatePem(privateKeyPem, keyId).toPublicJWK())
}