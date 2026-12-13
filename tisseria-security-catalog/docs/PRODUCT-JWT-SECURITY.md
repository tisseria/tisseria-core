# Sécurité JWT des backends produit (contrat)

Ce document décrit le **contrat cible** pour l’authentification des services métier Tisseria.  
Il complète `tisseria-api-gateway/docs/IMPLEMENTATION-CHECKLIST.md` et le README gateway.

## Principes

1. **Preuve cryptographique obligatoire** sur chaque requête protégée (Spring Security Resource Server).
2. **Aucun appel IAM** pour valider le JWT à chaque requête côté produit.
3. **Aucune confiance** dans les headers `X-Tisseria-`* en l’absence de JWT valide.
4. Les repos **produit** ne référencent **pas** Cognito — seulement l’**émetteur Tisseria** (`tisseria-internal`) ou une config de transition (`edge-cognito`).
5. La **clé de signature interne** est **indépendante de Cognito** : Cognito authentifie à la gateway ; la gateway **mint** un nouveau JWT RSA plateforme.

## Modes (`tisseria.security.jwt.mode`)

| Mode | Issuer JWKS | Usage |
| --- | --- | --- |
| `tisseria-internal` | `tisseria.security.jwt.issuer-uri` (ex. `https://identity.tisseria.local`) | **Cible** — token minté par la gateway après Cognito |
| `edge-cognito` | Issuer Cognito injecté au déploiement | **Transition** — Bearer Cognito jusqu’au backend |

Le module `tisseria-iam-lib` fournit :

- `JwtDecoder` + validators : `exp`, `iss`, algorithme autorisé ;
- `token_use == access` ;
- `client_id` présent ;
- `product_id` (interne) ou allowlist `client_id` selon le mode ;
- refus si le produit du token ne correspond pas à `tisseria.security.product-id` du service.

Configuration type (services **sans** clé privée) :

```yaml
tisseria:
  security:
    product-id: tisseria
    jwt:
      mode: tisseria-internal
      issuer-uri: ${TISSERIA_JWT_ISSUER}
      jwk-set-uri: ${TISSERIA_JWT_JWKS_URI}
```

**IAM** (profil local) : `JwtDecoder` **composite** Cognito + interne ; les routes `/auth/`** restent Cognito, `/access/**` et le reste acceptent le JWT minté par la gateway. JWKS local typique : `http://api.tisseria.com:8888/.well-known/jwks.json`.

Dépendance Maven : `com.tisseria:tisseria-iam-lib` (auto-config `TisseriaSecurityAutoConfiguration`).

La lib n’enregistre pas de `SecurityFilterChain` ; elle expose le bean `JwtDecoder` lorsque `jwk-set-uri` est défini et qu’aucun autre `JwtDecoder` n’existe (`@ConditionalOnMissingBean`). Chaque service câble explicitement `oauth2ResourceServer { jwt.decoder(jwtDecoder) }`.

## Access token interne Tisseria (mint gateway)

Émis **uniquement** par la gateway (`tisseria-iam-lib` / `TisseriaInternalJwtEncoder`), **après** validation du JWT Cognito, du **Host** (`client_id` ↔ produit), de la révocation (si activée), et résolution optionnelle de l’identité membership vers IAM.

Échange appliqué notamment sur `/api/**`, `/access/**`, `/tenants/**`, `/provisioning` (pas sur `/auth/**` public).

### Claims obligatoires

| Claim               | Description                                                            |
| ------------------- | ---------------------------------------------------------------------- |
| `iss`               | Issuer Tisseria (stable par environnement, hors Cognito)               |
| `sub`               | `externalId` fournisseur — en pratique le `sub` Cognito de la personne |
| `exp`, `iat`, `jti` | Durée courte (défaut mint 900 s, configurable)                         |
| `token_use`         | `access`                                                               |
| `product_id`        | `tisseria`, `escalia`, … (minuscules)                                  |
| `client_id`         | App client Cognito d’origine                                           |
| `caller_type`       | `H2M` ou `M2M`                                                         |

### Claims optionnels

| Claim       | Description                                                                                                                                              |
| ----------- | -------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `user_id`   | `membershipId` interne Tisseria lorsque la gateway a résolu une membership active pour le produit (sinon absent ; l’IAM résout aussi par `sub` + tenant) |
| `tenant_id` | Tenant demandé (header `X-Tisseria-Tenant-Id` ou contexte)                                                                                               |
| `scope`     | Scopes M2M utiles                                                                                                                                        |

Il n’existe **pas** de `userId` IAM séparé dans ce contrat : l’identifiant métier porté dans Effective Access et les API membership est `membershipId`.

### Non-goals du token interne

- Ne remplace **pas** Effective Access (`AccessContext`, permissions effectives, invalidation).
- Ne contient **pas** la liste complète des permissions.
- N’est **pas** la seule preuve sur `/auth/login` côté IAM (Cognito edge).

## Gestion des clés

### Origine de la paire RSA (dev et nprod)

| Environnement              | Comment la clé est obtenue                                                                                                                                                          |
| -------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Dev local**              | Génération **locale** une fois (OpenSSL), **pas** dérivée du pool Cognito. Script : `tisseria-api-gateway/docs/generate-local-jwt-keys.sh` (`openssl genrsa 2048` + export public). |
| **Nprod / prod (interim)** | Paire RSA **provisionnée par environnement** (ops : OpenSSL, PKI interne, ou futur Vault) — **une clé (ou jeu de clés avec** `kid`**) par env**, jamais commitée.                   |
| **Cognito**                | Clés **distinctes** : servent uniquement aux jetons edge login/M2M à la gateway.                                                                                                    |

### Qui tient quoi

| Élément | Gateway | IAM | Services produit |
| --- | --- | --- | --- |
| Clé privée de mint | Oui | Non | Non |
| JWKS public | Oui (`/.well-known/jwks.json`) | Consomme l’URI | Consomme l’URI |
| Validation Cognito | Oui (edge) | Oui (`/auth/**`, composite) | Non (cible : interne seulement) |

**Interim** : pas de Vault ; injection par variables (comme en prod cible). **Plus tard** : Vault/Secrets Manager alimente la gateway au boot ; `iss` + `TISSERIA_JWT_JWKS_URI` restent stables pour les backends.

### Variables (noms arrêtés)

| Variable | Qui | Rôle |
| --- | --- | --- |
| `TISSERIA_JWT_ISSUER` | Gateway + tous les consommateurs | Claim `iss` (ex. `https://identity.tisseria.local` en dev) |
| `TISSERIA_INTERNAL_JWT_SIGNING_PRIVATE_KEY_BASE64` | **Gateway seulement** | Clé privée PKCS#8 **DER en base64** (une ligne) — **recommandé** dev / CI |
| `TISSERIA_INTERNAL_JWT_SIGNING_PRIVATE_KEY` | **Gateway seulement** | PEM RSA complet, ou base64 PKCS#8 (détection auto sans en-têtes PEM) |
| `TISSERIA_INTERNAL_JWT_SIGNING_PRIVATE_KEY_LOCATION` | **Gateway seulement** | `file:` ou `classpath:` vers un PEM (optionnel ; résolution multi-chemins pour `.local-secrets`) |
| `TISSERIA_JWT_JWKS_URI` | IAM + produits | URI JWKS **public** — local : URL gateway ; prod : HTTPS stable |
| `TISSERIA_INTERNAL_JWT_ACCESS_TTL` | Gateway | Durée du token minté en secondes (défaut `900`) |

Propriétés YAML équivalentes (mint gateway) : `tisseria.security.jwt.mint.signing-private-key-base64`, `signing-private-key-pem`, `signing-private-key-location`. **Priorité** : PEM inline → base64 → fichier.

Les backends et l’IAM **ne lisent jamais** la clé privée.

### Processus local (dev)

1. Générer la paire (une fois) :
   ```bash
    cd tisseria-api-gateway && ./docs/generate-local-jwt-keys.sh
   ```

    (équivalent manuel : `openssl genrsa -out … 2048` puis `openssl rsa -pubout`.)
2. Configurer la **gateway** (profil `local`) — **une** forme suffit :
   ```bash
    export TISSERIA_JWT_ISSUER=https://identity.tisseria.local
    export TISSERIA_INTERNAL_JWT_SIGNING_PRIVATE_KEY_BASE64='…'   # openssl pkcs8 -topk8 -nocrypt -in … -outform DER | base64 | tr -d '\n'
    export TISSERIA_COGNITO_TISSERIA_MACHINE_CLIENT_SECRET='…'
   ```
3. **JWKS** : pas de fichier `jwks.json` à maintenir à la main si la gateway mint — elle publie :

   `http://api.tisseria.com:8888/.well-known/jwks.json`
4. **IAM** et chaque **service produit** :
   ```bash
    export TISSERIA_JWT_ISSUER=https://identity.tisseria.local
    export TISSERIA_JWT_JWKS_URI=http://api.tisseria.com:8888/.well-known/jwks.json
   ```
5. Secrets **hors git** (`.gitignore`), même discipline que `TISSERIA_COGNITO_`*.

### Nprod / prod (interim)

1. Générer ou importer une paire RSA **dédiée à l’environnement** (≠ clés Cognito, ≠ clé d’un autre env).
2. Injecter la **privée** uniquement sur les instances **gateway** (base64, PEM, ou secret monté).
3. Exposer le JWKS via la gateway (ou endpoint identity) ; tous les services reçoivent `TISSERIA_JWT_JWKS_URI` + `TISSERIA_JWT_ISSUER`.
4. Planifier rotation via nouveau `kid` + double JWKS avant retrait de l’ancienne clé (procédure ops à formaliser).

### Migration Vault (sans changer les services)

1. Gateway : lecture de la clé privée depuis Vault au démarrage (remplace les variables ci-dessus).
2. JWKS : toujours servi au même URI HTTPS ; contenu alimenté par Vault/PKI.
3. Backends et IAM : **inchangés** tant que `iss` et l’URI JWKS restent stables.

### Ce qu’on ne fait pas

- Pas de HMAC partagé copié sur tous les pods.
- Pas de signature du JWT Cognito avec le client secret produit.
- Pas de dérivation de la clé interne depuis les clés JWKS Cognito AWS.

## Révocation

Validation JWT locale **insuffisante** en cas de compromission. La gateway peut interroger IAM (`/internal/v1/revocations/check`) avant le mint ; fail-closed configurable. Les produits restent sur validation JWKS + règles métier.

## Références

- Gateway : `tisseria-api-gateway/README.md`, registre `client_id → product_id` (`GET /internal/v1/clients`).
- IAM : Effective Access par `externalId` + `tenantId` + produit ; `membershipId` dans `AccessContext`.
- Lib : `tisseria-iam-lib` (`SigningPrivateKeyLoader`, `TisseriaInternalJwtEncoder`).
- Catalogue ACL : permissions métier, pas l’émission JWT.