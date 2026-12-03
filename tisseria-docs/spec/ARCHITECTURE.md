# Architecture

Portail privé pour les développeurs et les agents qui intègrent les API Tisseria. Tisseria est aussi consommateur de ses propres capacités. Pas de base, pas de CMS, pas de sandbox branchée sur IAM, Cognito ou Kafka.

## Pile

Next.js, TypeScript, Fumadocs / MDX, Scalar pour l'OpenAPI consommateur, shadcn/ui, Tailwind, thèmes clair et sombre. Versions compatibles verrouillées au moment de l'implémentation. Écart de version signalé avant tout remplacement de technologie.

Déploiement privé. Le contrôle d'accès d'équipe est un prérequis de la première publication : les contrats contiennent, à la source, des routes internes. `llms.txt` et `llms-full.txt` sont générés depuis les contenus autorisés et protégés comme le reste du site. Pas d'indexation publique. Aucun secret dans le navigateur, les logs ou les fixtures.

Scalar affiche le contrat consommateur, avec les exemples. Les appels réseau de Scalar vers les API réelles sont désactivés.

Multiflex est une inspiration de portail documentaire, pas une dépendance et pas une base à copier. La gateway Multiflex reste une référence distincte pour `tisseria-api-gateway` uniquement.

## Deux couches

**Plateforme.** Guides écrits à la main, stables pour tout service futur. Ils décrivent ce que l'appelant voit sur la gateway.

| Surface | Comportement |
| --- | --- |
| Host | `api.tisseria.com` sélectionne le produit `tisseria`. `{produit}.api.tisseria.com` sélectionne ce produit. Aujourd'hui : `escalia.api.tisseria.com`. Le `productCode` n'est pas un paramètre de confiance fourni par le client. |
| `POST /auth/**`, `GET /auth/**` | Proxy IAM. Le Bearer Cognito de l'appelant est inchangé. Rewrite gateway : `/auth/{reste}` → `/api/v1/auth/{reste}`. |
| `/access/**` | Proxy IAM. Rewrite : `/access/{reste}` → `/api/v1/access/{reste}`. |
| `/api/**` sur le host produit | La gateway valide le JWT Cognito, contrôle host, `client_id` et révocation, mint un JWT interne, puis transmet au backend du produit. |
| `GET /v1/products/permissions` sur le host produit | Catalogue de ce produit. Rewrite : `/api/v1/products/{productCode}/permissions`, `productCode` pris sur le host. |
| `GET /.well-known/jwks.json` | JWKS du JWT interne, servi par la gateway. |

Local : hosts `127.0.0.1 api.tisseria.com` et `127.0.0.1 escalia.api.tisseria.com`. Gateway `8888`, IAM `8081`, catalogue `8080`. Base d'exemple : `http://api.tisseria.com:8888`. Le schéma et le port de production suivent l'environnement ; les noms de host sont ceux déjà déclarés par la gateway. Le guide de démarrage pointe vers `tisseria-api-gateway/docs/LOCAL-SETUP.md` au lieu de recopier les secrets.

**Modules.** Chaque API documentable est un dossier `modules/<id>/` avec un `module.yaml`. Le sommaire, la recherche, Scalar et `llms.txt` sont générés depuis ces manifestes. Le schéma est dans [MODULES.md](MODULES.md).

Un module de documentation n'est ni un produit ni un nouveau process. Un produit est un host. Un service métier du produit `tisseria` réutilise `api.tisseria.com` et, par défaut, le préfixe `/api/**` déjà routé. Il n'obtient une route gateway dédiée que si son chemin public n'est pas couvert par cette règle.

## Parcours

L'accueil propose trois tâches. Les pages de module viennent ensuite.

| Parcours | Contenu |
| --- | --- |
| Humain | `POST /auth/login`, puis `POST /auth/login/challenges/{challengeId}/respond` tant que `status` vaut `CHALLENGE_REQUIRED`, puis appels `/api/**` avec le Bearer obtenu. Statuts de succès du contrat : `AUTHENTICATED`, `CHALLENGE_REQUIRED`. |
| Machine | `POST /auth/m2m/token`, puis `/api/**`. Le secret client ne va pas dans le navigateur. |
| Backend | Le service vérifie le JWT interne avec `tisseria-iam-lib` et le JWKS de la gateway. Il ne référence pas Cognito. Claims obligatoires du contrat `tisseria-security-catalog/docs/PRODUCT-JWT-SECURITY.md` : `iss`, `sub`, `exp`, `iat`, `jti`, `token_use=access`, `product_id`, `client_id`, `caller_type` (`H2M` ou `M2M`). `sub` est le subject fournisseur, pas l'identifiant interne. |

Pages plateforme courtes, à côté des parcours : hosts, séquence d'authentification, erreurs, claims. Les exemples curl visent le host gateway, pas le port du service.

## Contrat plateforme non stabilisé

Ces sujets ont une direction dans les checklists, pas un contrat figé. Le portail les nomme comme tels. Il ne les simule pas et n'invente pas de schéma.

- Annotation de méthode (`@PreAuthorize`, `AccessGuard` ou `@RequiresPermission` local). `@RequiresPermission`, si elle est retenue, reste une annotation du service, branchée sur le Method Security Spring via `AuthorizationManager`. Elle n'est pas une bibliothèque partagée imposée. Le domaine n'est pas annoté.
- Cache `AccessContext` côté produit. `validUntil` est une borne supérieure lue dans la réponse, pas une garantie inventée par le portail. `expiredAt` suit le schéma `RestrictedPermissionResponse`.
- Événements d'invalidation. AsyncAPI n'est généré que lorsqu'un contrat existe.
- mTLS gateway → backend. Le profil Spring `mtls` existe ; la doc ne le présente pas comme la décision d'authentification des backends. Les backends authentifient la gateway par le JWT interne.
- OpenAPI de `GET /internal/v1/revocations/check`. L'endpoint est consommé par la gateway ; il est absent du contrat IAM versionné. Il reste hors du portail tant que le contrat n'est pas publié, et il resterait interne ensuite.

## Première coupe

1. Shell privé, trois parcours, page hosts.
2. Modules `identity`, `access`, `catalog`, chacun avec son contrat consommateur.
3. Playground Auth en rejeu de fixtures.
4. Page backend : claims, JWKS, `tisseria-iam-lib`.

Accès effectif et gateway obtiennent un playground quand leurs fixtures de test sont exportées. Le cache et le Method Security attendent un contrat stabilisé.

## Arborescence cible de l'application

```text
tisseria-docs/
  spec/                          ce brief
  modules/<id>/module.yaml
  app/
  components/{documentation,api-reference,playgrounds}/
  content/platform/              guides écrits à la main
  content/modules/<id>/          guides du module
  contracts/vendor/              copies figées des OpenAPI sources
  contracts/consumer/            projections générées, affichées par Scalar
  fixtures/<id>/
  scripts/{project-consumer-contract.ts,validate-contracts.ts,generate-llms.ts,build-nav.ts}
  tests/
```

Le sommaire est produit par `build-nav.ts` à partir des manifestes dont `status` est `stable`. Un module `draft` reste visible pour l'équipe avec un badge, hors du parcours par défaut.
