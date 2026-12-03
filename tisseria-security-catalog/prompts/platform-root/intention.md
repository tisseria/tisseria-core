# Intention — racine workspace Security Catalog

## Description

Ce document fixe l’intention du dépôt **tisseria-security-catalog** dans le cadre Yadra : formaliser le **référentiel versionné** des définitions de sécurité (permissions, regroupements commerciaux, modèles de rôles optionnels) pour les produits Tisseria. Le runtime d’autorisation vit dans **tisseria-iam-service** ; ici on ne déploie **aucun** serveur catalogue, Kafka dédié ni UI.

Les artefacts sont versionnés dans Git, validés en CI, publiés vers IAM par **pipeline approuvé** (REST). Les permissions effectives dans les produits résultent toujours de IAM (rôles + droits commerciaux), pas de ce dépôt seul.

**Périmètre inclus :** schémas et validateurs du format produit ; règles de gouvernance et publication ; fixtures fictives Escalia / DocFlow / Tisseria (non normatives pour la prod).

**Périmètre exclu :** backend IAM ; console Tisseria ; CRUD opérationnel des forfaits ; facturation ; audit service complet.

## Préséance

Vision V1.0 (catalogue = référentiel associé à IAM) ; CDC IAM v1.0 / CAT-* ; DCT IAM pour la frontière REST/outbox (catalogue **sans** événement Kafka dédié).

## Stack scellée (runtime)

| Élément | Valeur |
|---------|--------|
| Langage | **Java 25** (LTS) |
| Framework | **Spring Boot 4.2** (BOM 4.2.x) |
| Build | **Maven** |

**Interdit :** Kotlin, Gradle. Même stack que `tisseria-iam-service` et `tisseria-iam-lib`.

Dans les `*.project.ksl` : `runtime = "java"`, `build = "maven"` — **jamais** `kotlin` / `gradle`.

## Layout cible (après matérialisation)

- `ksl/` — `KSL_PROJECT_HOME`
- `src/` — `PROJECT_HOME` Maven (`pom.xml` à la racine, avec `src/`)
- `prompts/` — Doc First
- `tools/` ou `ci/` — validateurs (spec `catalog-format`)

## Références sources

- `/Users/mac/IdeaProjects/tisseria/tisseria/.github/tisseria-vision-produit-v1.0.pdf`
- `/Users/mac/IdeaProjects/tisseria/tisseria/tisseria-iam-service/tisseria-iam-cahier-des-charges-v0.6.pdf` (CAT-04)
- IAM consommation : `tisseria-iam-service` → spec `catalog-import`