# Sécurité JWT des backends produit (contrat)

Ce document décrit le **contrat cible** pour l’authentification des services métier Tisseria.  
Il complète `tisseria-iam-service/docs/tisseria-api-gateway-v1.0/ARCHITECTURE.md`.

## Principes

1. **Preuve cryptographique obligatoire** sur chaque requête protégée (Spring Security Resource Server).
2. **Aucun appel IAM** pour valider le JWT à chaque requête.
3. **Aucune confiance** dans les headers `X-Tisseria-*` (ou équivalent) en l’absence de JWT valide.
4. Les repos **produit** ne référencent **pas** Cognito (pool, région, domaine AWS) — seulement l’**émetteur Tisseria** (cible) ou une propriété d’environnement fournie par le **starter** (transition).

## Modes (`tisseria.security.jwt.mode`)

| Mode | Issuer JWKS | Usage |
| --- | --- | --- |
| `tisseria-internal` | `tisseria.security.jwt.issuer-uri` (ex. `https://identity.tisseria.com`) | **Cible** — token minté par la gateway après Cognito |
| `edge-cognito` | Issuer Cognito injecté au déploiement (pas dans le code source produit) | **Transition** — Bearer Cognito jusqu’au backend |

Le module starter (futur artefact Maven dans ce périmètre ou dépendance partagée) fournit :

- `JwtDecoder` + validators : `exp`, `iss`, algorithme autorisé ;
- `token_use == access` (claim Tisseria ou Cognito selon mode) ;
- `client_id` ou `azp` présent ;
- **`product_id`** (interne) ou contrôle `client_id ∈ allowlist` déclarative pour ce service ;
- refus des tokens dont le produit ne correspond pas à `tisseria.security.product-id` du service.

Configuration type (fournie par **`tisseria-iam-lib`** — auto-config `JwtDecoder`) :

```yaml
tisseria:
  security:
    product-id: tisseria
    jwt:
      mode: tisseria-internal   # ou edge-cognito
      issuer-uri: ${TISSERIA_INTERNAL_JWT_ISSUER}
      jwk-set-uri: ${TISSERIA_INTERNAL_JWT_JWKS_URI}
      audience: tisseria-api    # optionnel, si utilisé
      allowed-client-ids: []    # optionnel en mode cognito ; vide = dérivé du registre déployé
```

Dépendance Maven : `com.tisseria:tisseria-iam-lib:0.1.0-SNAPSHOT` (voir README du module).

La lib **n’enregistre pas** de `SecurityFilterChain`. Elle enregistre le bean `JwtDecoder` (`tisseriaJwtDecoder`, `TisseriaSecurityAutoConfiguration` → `TisseriaJwtDecoderBuilder`) lorsque `tisseria.security.jwt.jwk-set-uri` est défini et qu’aucun autre `JwtDecoder` n’existe (`@ConditionalOnMissingBean`).

Chaque service produit déclare sa chaîne et **passe ce bean** à `jwt.decoder(...)`. À chaque requête `Authorization: Bearer`, `JwtAuthenticationProvider` appelle `decode` dessus. Un `jwt {}` vide ne le nomme pas : Spring le résout quand même s’il est unique, mais le câblage explicite ci-dessous est celui retenu.

### Kotlin

```kotlin
@Bean
fun securityFilterChain(http: HttpSecurity, jwtDecoder: JwtDecoder): SecurityFilterChain =
    http
        .csrf { it.disable() }
        .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
        .authorizeHttpRequests { auth ->
            auth.requestMatchers("/api/v1/**").authenticated()
        }
        .oauth2ResourceServer { oauth ->
            oauth.jwt { jwt -> jwt.decoder(jwtDecoder) }
        }
        .build()
```

### Java

```java
@Bean
SecurityFilterChain securityFilterChain(HttpSecurity http, JwtDecoder jwtDecoder) throws Exception {
    return http
        .csrf(csrf -> csrf.disable())
        .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(auth -> auth
            .requestMatchers("/api/v1/**").authenticated())
        .oauth2ResourceServer(oauth2 -> oauth2
            .jwt(jwt -> jwt.decoder(jwtDecoder)))
        .build();
}
```

`jwtDecoder` est le bean de la lib. Si le service en déclare un autre, `@ConditionalOnMissingBean` empêche la lib d’en créer un second. Plusieurs beans `JwtDecoder` font échouer le démarrage.

## Access token interne Tisseria (mint gateway)

Émis **uniquement** par la gateway (ou un composant dédié stateless signé avec la même clé), **après** validation du JWT Cognito et des barrières host / `client_id` / révocation.

### Claims obligatoires

| Claim | Description |
| --- | --- |
| `iss` | Issuer Tisseria (stable, hors Cognito) |
| `sub` | Subject fournisseur (Cognito `sub`) — **pas** forcément `userId` |
| `exp`, `iat` | Durée **courte** (ex. 5–15 min, à fixer en prod) |
| `jti` | Identifiant token (révocation / audit) |
| `token_use` | `access` |
| `product_id` | `escalia`, `tisseria`, `docflow` (minuscules) |
| `client_id` | App client Cognito d’origine |
| `caller_type` | `H2M` ou `M2M` |

### Claims optionnels

| Claim | Description |
| --- | --- |
| `user_id` | Identifiant interne Tisseria si déjà résolu à la gateway |
| `scope` / `scp` | Scopes M2M utiles |
| `tenant_id` | Tenant demandé (déclaratif, à croiser avec Effective Access) |

### Non-goals du token interne

- Ne remplace **pas** Effective Access (`@PreAuthorize`, cache `AccessContext`, miss IAM).
- Ne contient **pas** la liste complète des permissions (trop volumineux / stale).
- N’est **pas** accepté sur les routes publiques `/auth/**` côté IAM (reste Cognito edge).

## Gestion des clés — interim (variables d’environnement)

**Aujourd’hui** : pas de Vault ; **même modèle** qu’en prod (signature asymétrique), clés injectées par **variables d’environnement**. **Plus tard** : remplacer la source par Vault (Transit/PKI) sans changer le contrat JWT ni les `JwtDecoder` côté services (même `iss`, même JWKS, autre chargement de la clé privée côté gateway).

### Variables (noms arrêtés)

| Variable | Qui | Rôle |
| --- | --- | --- |
| `TISSERIA_INTERNAL_JWT_ISSUER` | Gateway + tous les services | Claim `iss` attendu (ex. `https://identity.tisseria.com` en prod, URL stable par env) |
| `TISSERIA_INTERNAL_JWT_SIGNING_PRIVATE_KEY` | **Gateway seulement** | PEM **RSA** (ou EC) **privée** — mint du token interne. **Ne jamais** donner aux backends. |
| `TISSERIA_INTERNAL_JWT_JWKS_URI` | **Tous les services** (dont gateway si auto-vérif) | URI du **JWKS public** (fichier `file:` en local, HTTPS interne en prod). Spring `JwtDecoder` consomme cette URI. |
| `TISSERIA_INTERNAL_JWT_ACCESS_TTL` | Gateway | Durée de vie secondes (ex. `900`) — optionnel, défaut documenté |

Backends **ne lisent que** `TISSERIA_INTERNAL_JWT_JWKS_URI` + `TISSERIA_INTERNAL_JWT_ISSUER` (+ `tisseria.security.product-id` dans le starter). Pas de clé privée sur les pods métier.

### Processus local (dev)

1. Générer une paire (une fois par machine ou équipe) :
   ```bash
   openssl genrsa -out tisseria-internal-jwt-private.pem 2048
   openssl rsa -in tisseria-internal-jwt-private.pem -pubout -out tisseria-internal-jwt-public.pem
   ```
2. Publier un **JWKS** minimal à partir de la clé publique (fichier local ou petit endpoint gateway — à fournir au mint). En dev, un `jwks.json` sur disque + `TISSERIA_INTERNAL_JWT_JWKS_URI=file:/chemin/jwks.json` suffit.
3. Exporter avant de lancer la **gateway** :
   ```bash
   export TISSERIA_INTERNAL_JWT_ISSUER=https://identity.tisseria.local
   export TISSERIA_INTERNAL_JWT_SIGNING_PRIVATE_KEY="$(cat tisseria-internal-jwt-private.pem)"
   export TISSERIA_INTERNAL_JWT_JWKS_URI=file:/chemin/vers/jwks.json
   ```
4. Chaque **service produit** (au mint activé sur `/api/**`) :
   ```bash
   export TISSERIA_INTERNAL_JWT_ISSUER=https://identity.tisseria.local
   export TISSERIA_INTERNAL_JWT_JWKS_URI=file:/chemin/vers/jwks.json
   ```
5. Secrets PEM **hors git** (`.gitignore`, jamais commités). Même règle que `TISSERIA_COGNITO_*`.

### Migration Vault (sans changer les services)

1. Gateway : lire la clé privée depuis Vault au boot au lieu de `TISSERIA_INTERNAL_JWT_SIGNING_PRIVATE_KEY`.
2. JWKS : servi par un endpoint signé (gateway ou identity) alimenté par Vault ; `TISSERIA_INTERNAL_JWT_JWKS_URI` pointe vers cet HTTPS.
3. Backends : **inchangés** tant que l’URI JWKS et `iss` restent stables.

### Ce qu’on ne fait pas

- Pas de HMAC partagé entre tous les services (secret symétrique copié partout).
- Pas de « signer le JWT Cognito avec le client secret » — Cognito reste validé via JWKS Cognito **à la gateway** ; le token produit est un **nouveau** JWT signé avec la clé plateforme.

## Révocation

Validation JWT locale **insuffisante** en cas de compromission. Le starter doit s’intégrer au **même mécanisme de révocation** que la gateway (état partagé, fail-closed si configuré) — détaillé dans ARCHITECTURE.md § Révocation. En transition `edge-cognito`, mêmes règles sur le token Cognito.

## Références

- Gateway : registre `client_id → product_id` (`GET /internal/v1/clients`).
- IAM : login / Effective Access inchangés.
- Catalogue ACL (ce repo) : permissions métier, pas l’émission JWT.