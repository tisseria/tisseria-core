# Tisseria API Gateway

Gateway Tisseria basée sur Spring Cloud Gateway Server MVC.

Checklist de suivi : [`docs/IMPLEMENTATION-CHECKLIST.md`](docs/IMPLEMENTATION-CHECKLIST.md).

Principes de la première tranche :

- Spring MVC / servlet uniquement ; aucune dépendance WebFlux ;
- l'IAM reste la source de vérité pour les clients Cognito et les identités internes ;
- la Gateway gardera en mémoire, avec Caffeine, le registre client et la résolution
  `(productId, subject) -> userId` ;
- les routes publiques sont déclarées par préfixe (`/auth/**`, `/access/**`), pas
  endpoint par endpoint ;
- les réponses IAM et les tokens ne sont pas transformés par la Gateway.

## Développement local

```bash
mvn test
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

L'IAM local est attendu sur `http://localhost:8081`.

## Tranche 2 (client registry IAM)

- `IamInternalClient` : `GET /internal/v1/clients` et `GET /internal/v1/identities/resolve`
  avec jeton M2M Cognito (`tisseria.gateway.machine-auth`).
- `ClientRegistryRefresher` : refresh au démarrage puis toutes les 2 minutes (configurable).
- `ClientRegistryHolder` : registre `clientId → (productId, callerType)` en mémoire.
- `CachedIdentityResolver` : cache Caffeine + appel IAM sur miss.
- `TrustedHostProductResolver` + filtre `AuthProductCodeEnrichmentFilter` : le produit
  est extrait du `Host` (`api.tisseria.com` → `tisseria`, `escalia.api.tisseria.com`
  → `escalia`). La gateway ne maintient pas de liste de produits dupliquée :
  l’existence et l’appartenance du produit sont vérifiées par le registre IAM
  `clientId → productId`.

Variables locales typiques :

```bash
export TISSERIA_COGNITO_TISSERIA_MACHINE_CLIENT_SECRET=...
# JWT interne (mint /api — documenté, mint non branché encore)
export TISSERIA_INTERNAL_JWT_ISSUER=https://identity.tisseria.local
export TISSERIA_INTERNAL_JWT_SIGNING_PRIVATE_KEY="$(cat /chemin/tisseria-internal-jwt-private.pem)"
export TISSERIA_INTERNAL_JWT_JWKS_URI=file:/chemin/jwks.json
```

Processus clés (interim → Vault) : `tisseria-security-catalog/docs/PRODUCT-JWT-SECURITY.md`.

Le client machine doit avoir le scope Cognito `tisseria-iam/gateway-internal`.

`/etc/hosts` (exemple) :

```text
127.0.0.1 api.tisseria.com escalia.api.tisseria.com
```

## Prochaines tranches

1. Révocation partagée et contrôle des scopes par route.
2. mTLS gateway→produit.
3. Tests d'intégration MVC avec un backend produit utilisant `tisseria-iam-lib`.

## Routes métier locales

Les routes `/api/**` sont sélectionnées par le host :

- `api.tisseria.com` → `TISSERIA_PRODUCT_BACKEND_URI` (défaut `http://localhost:8091`) ;
- `escalia.api.tisseria.com` → `ESCALIA_PRODUCT_BACKEND_URI` (défaut `http://localhost:8092`).

Le mint interne est volontairement désactivé par défaut. Pour activer `/api/**` en local :

```bash
export TISSERIA_INTERNAL_JWT_MINT_ENABLED=true
export TISSERIA_INTERNAL_JWT_SIGNING_PRIVATE_KEY="$(cat /chemin/tisseria-internal-jwt-private.pem)"
export TISSERIA_INTERNAL_JWT_ISSUER=https://identity.tisseria.local
```

Sans ces variables, `/api/**` répond `503` au lieu de devenir une route non protégée.

## Révocation et mTLS

Pour chaque appel `/api/**`, la gateway interroge le contrôle interne IAM
`/internal/v1/revocations/check` avec son jeton M2M. Le mode local est fail-closed :
IAM indisponible → `503`, token révoqué → `401`.

Le mTLS sortant s'active avec le profil `mtls` :

```bash
export TISSERIA_MTLS_CLIENT_CERTIFICATE="$(cat client.crt)"
export TISSERIA_MTLS_CLIENT_PRIVATE_KEY="$(cat client.key)"
export TISSERIA_MTLS_CA_CERTIFICATE="$(cat product-ca.crt)"
mvn spring-boot:run -Dspring-boot.run.profiles=local,mtls
```

Le bundle SSL est celui de Spring Boot `RestClient` utilisé par Gateway MVC.
Les URI produit doivent alors être en `https://`; les backends doivent exiger le
certificat client et valider la CA Tisseria.
