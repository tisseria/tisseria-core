# Intention — racine tisseria-iam-lib

## Description

Workspace Yadra pour l’artefact Maven **`tisseria-iam-lib`** : bibliothèque Java intégrée aux backends / BFF consommateurs. **Ce n’est pas un microservice** : pas de déploiement autonome, pas d’API REST exposée par la lib, pas de base de données.

## Préséance

1. Annexe Cognito v1.0 (M2M, client_credentials)
2. CDC v1.0 (composant IAM Lib)
3. Zip Java `Tisseria-Cognito-Java-v1.0.zip` — **illustration** uniquement

## Stack scellée

| Élément | Valeur |
|---------|--------|
| Langage | **Java 25** (LTS) |
| Framework | **Spring Boot 4.2** + Spring Security OAuth2 Client (BOM 4.2.x) |
| Build | **Maven** (artefact JAR) |

**Interdit :** Kotlin, Gradle. Aligné sur IAM et Security Catalog. Le zip Java v1.0 reste **illustration** (anciennes versions) — ne pas le recopier comme BOM.

## Layout

- `ksl/` — specs
- `lib/` — sources générées (`PROJECT_HOME`)
- `prompts/` — Doc First

## Références

Repo `tisseria-iam-service` → specs `machine-authentication`, `product-registration`.
