# Checklist d'implémentation Tisseria

Document de suivi de la gateway, de `tisseria-iam-lib` et de l'intégration produit.

Légende : `[x]` terminé · `[~]` en cours / partiel · `[ ]` à faire.

## 1. Fondation locale

- [x] Contrats `/auth` et `/access` consommés depuis le contrat OpenAPI IAM
  (pas de copie OpenAPI dans la gateway).
- [x] Gateway Spring Cloud Gateway Server WebMVC.
- [x] Aucun WebFlux dans la gateway.
- [x] Gateway locale sur `8888`.
- [x] IAM local sur `8081`.
- [x] DNS local :
  - `127.0.0.1 api.tisseria.com`
  - `127.0.0.1 escalia.api.tisseria.com`
- [x] CORS pour le backoffice.
- [x] Backoffice branché sur la gateway.

## 2. Routage et identification produit

- [x] `/auth/**` → IAM.
- [x] `/access/**` → IAM.
- [x] Produit extrait du hostname :
  - `api.tisseria.com` → `tisseria`
  - `escalia.api.tisseria.com` → `escalia`
- [x] Aucun `productCode` public utilisé comme source de confiance.
- [x] Host inconnu refusé.
- [ ] Valider strictement les hosts côté TLS / ingress en environnement déployé.
- [ ] Ajouter les vrais backends produit.
- [ ] Remplacer les URI locales par les URI d'environnement.

## 3. Registre IAM et cache

- [x] Client IAM `GET /internal/v1/clients`.
- [x] Résolution IAM `GET /internal/v1/identities/resolve`.
- [x] Authentification M2M de la gateway.
- [x] Cache Caffeine du registre client.
- [x] Refresh au démarrage et périodique.
- [x] Cache Caffeine des identités.
- [ ] Documenter et versionner le contrat OpenAPI de révocation.
- [ ] Tester le refresh IAM indisponible et la conservation du dernier snapshot valide.

## 4. `tisseria-iam-lib`

- [x] Configuration `tisseria.security.*`.
- [x] Auto-configuration Spring Boot.
- [x] `JwtDecoder` pour JWT interne Tisseria.
- [x] Mode de transition `edge-cognito`.
- [x] Encoder JWT interne RSA.
- [x] Claims internes : `iss`, `sub`, `exp`, `iat`, `jti`, `product_id`, `client_id`, `caller_type`.
- [x] Clé privée injectée par variable d'environnement en local.
- [x] JWKS public exposable par la gateway.
- [ ] Rotation de clés avec plusieurs `kid`.
- [ ] Remplacer la variable privée par Vault.
- [ ] Publier l'artefact Maven dans le repository partagé.

## 5. Sécurité JWT gateway

- [x] Validation de l'access token Cognito avant `/api/**`.
- [x] Vérification `client_id → productId`.
- [x] Vérification host ↔ produit.
- [x] Mint du JWT interne Tisseria.
- [x] Remplacement du Bearer Cognito par le JWT interne vers le backend.
- [x] Fail-closed si le mint n'est pas configuré.
- [ ] Tester avec un vrai access token Cognito.
- [ ] Vérifier les scopes par route.
- [ ] Ajouter une politique explicite H2M / M2M par route.
- [ ] Ajouter rate limiting et timeouts de production.

## 6. Révocation

- [x] Endpoint IAM de contrôle de révocation.
- [x] Appel de contrôle par la gateway avant mint.
- [x] Token révoqué → `401`.
- [x] IAM indisponible → `503` en fail-closed.
- [ ] Ajouter le contrat OpenAPI de `/internal/v1/revocations/check`.
- [ ] Ajouter tests automatisés révoqué / non révoqué / dépendance indisponible.
- [ ] Vérifier la cohérence avec Redis en environnement partagé.
- [ ] Ne pas utiliser un cache de révocation qui affaiblit la garantie immédiate.

## 7. mTLS gateway → backend

- [x] Profil Spring `mtls`.
- [x] SSL bundle client Spring Boot MVC.
- [x] Certificat client, clé privée et CA configurables par environnement.
- [ ] Configurer les certificats réels.
- [ ] Backend configuré pour exiger le certificat client.
- [ ] Tester handshake valide.
- [ ] Tester certificat absent/refusé.
- [ ] Tester certificat expiré ou signé par une mauvaise CA.

## 8. Backend produit

- [x] Security Catalog utilise `tisseria-iam-lib`.
- [x] JWT interne obligatoire sur `/api/v1/**`.
- [x] Validation locale par JWKS, sans appel IAM pour chaque JWT.
- [x] Test HTTP gateway → endpoint backend.
- [ ] Ajouter `@PreAuthorize` / `AccessGuard`.
- [ ] Ajouter le cache `AccessContext` côté produit.
- [ ] Tester un accès autorisé et un accès refusé par tenant.
- [ ] Refuser les headers internes contradictoires.

## 9. Tests et qualité

- [x] Tests unitaires gateway.
- [x] Tests `tisseria-iam-lib`.
- [x] Tests IAM existants.
- [x] Tests Security Catalog existants.
- [x] Test d'intégration gateway → backend HTTP.
- [ ] Test backoffice → gateway → IAM avec Cognito réel.
- [ ] Test cross-product : token Tisseria sur host Escalia.
- [ ] Test token expiré.
- [ ] Test token `id` au lieu de `access`.
- [ ] Test host inconnu.
- [ ] Test révocation.
- [ ] Test mTLS.
- [ ] Test chemins encodés et headers spoofés.

## 10. Livraison production

- [ ] Secrets hors dépôt.
- [ ] Clé privée uniquement gateway / Vault.
- [ ] JWKS public disponible et versionné par `kid`.
- [ ] Backends non exposés directement par défaut.
- [ ] mTLS activé partout.
- [ ] Logs sans tokens, clés ni secrets.
- [ ] Métriques gateway : refus JWT, mismatch produit, révocation, erreurs IAM.
- [ ] Runbook démarrage local.
- [ ] Documentation consommateurs Java/Kotlin.
- [ ] Commit initial et remote du dépôt gateway.
