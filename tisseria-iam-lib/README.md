# tisseria-iam-lib

Bibliothèque partagée : **mint** JWT interne Tisseria (gateway) et **JwtDecoder** pour les services produit.

## Consommateur (backend produit)

```yaml
tisseria:
  security:
    product-id: tisseria
    jwt:
      mode: tisseria-internal
      issuer-uri: ${TISSERIA_INTERNAL_JWT_ISSUER}
      jwk-set-uri: ${TISSERIA_INTERNAL_JWT_JWKS_URI}
      audience: ""
      allowed-client-ids: []
```

Dépendance Maven :

```xml
<dependency>
    <groupId>com.tisseria</groupId>
    <artifactId>tisseria-iam-lib</artifactId>
    <version>0.1.0-SNAPSHOT</version>
</dependency>
```

Auto-config enregistre un `JwtDecoder` si `tisseria.security.jwt.jwk-set-uri` est défini et qu’aucun autre bean `JwtDecoder` n’existe.

La chaîne de filtres reste dans le service. Elle reçoit ce bean et le passe à `jwt.decoder(jwtDecoder)` (Kotlin et Java). `decode` est appelé à chaque Bearer. Exemples : `tisseria-security-catalog/docs/PRODUCT-JWT-SECURITY.md`.

## Gateway (mint + JWKS)

```yaml
tisseria:
  security:
    jwt:
      mode: edge-cognito
      issuer-uri: https://cognito-idp.../
      jwk-set-uri: https://cognito-idp.../.well-known/jwks.json
      mint:
        enabled: true
        issuer-uri: ${TISSERIA_INTERNAL_JWT_ISSUER}
        signing-private-key-location: ${TISSERIA_INTERNAL_JWT_SIGNING_PRIVATE_KEY_LOCATION:file:.local-secrets/tisseria-internal-jwt-private.pem}
        # optionnel (Vault / CI) : signing-private-key-pem
```

Voir `tisseria-security-catalog/docs/PRODUCT-JWT-SECURITY.md`.