# Configuration locale

## 1. Prérequis

```text
127.0.0.1 api.tisseria.com
127.0.0.1 escalia.api.tisseria.com
```

Services locaux :

- IAM : `8081`
- Gateway : `8888`
- Security Catalog (backend produit de test) : `8080`

## 2. Secrets nécessaires pour `/auth` et `/access`

Ces secrets viennent de Cognito et ne sont pas générés par la gateway.

### IAM — client humain

Le secret du client humain configuré dans `tisseria-iam-service` :

```bash
export TISSERIA_COGNITO_TISSERIA_HUMAN_CLIENT_SECRET='...'
```

### Gateway → IAM — client machine

Le secret du client machine autorisé avec le scope :

```text
tisseria-iam/gateway-internal
```

```bash
export TISSERIA_COGNITO_TISSERIA_MACHINE_CLIENT_SECRET='...'
```

Le même secret doit être disponible :

- dans l'IAM pour son client machine ;
- dans la gateway pour appeler `/internal/v1/clients`,
  `/internal/v1/identities/resolve` et `/internal/v1/revocations/check`.

## 3. Clé JWT interne Tisseria pour `/api/**`

Cette clé est indépendante de Cognito. Elle sert à signer le JWT interne
que la gateway transmet aux backends.

Créer une paire RSA locale :

```bash
./docs/generate-local-jwt-keys.sh
```

La gateway garde uniquement la clé privée. Elle expose la clé publique via :

```text
http://api.tisseria.com:8888/.well-known/jwks.json
```

Par défaut, le profil `local` charge la clé depuis un fichier (répertoire de
travail = racine `tisseria-api-gateway`, après `./docs/generate-local-jwt-keys.sh`) :

```yaml
tisseria.security.jwt.mint.signing-private-key-location: file:.local-secrets/tisseria-internal-jwt-private.pem
```

Pour surcharger le chemin (autre machine, Docker, IDE) :

```bash
export TISSERIA_INTERNAL_JWT_SIGNING_PRIVATE_KEY_LOCATION=file:/chemin/absolu/tisseria-internal-jwt-private.pem
```

Variables optionnelles :

```bash
export TISSERIA_INTERNAL_JWT_MINT_ENABLED=true
export TISSERIA_INTERNAL_JWT_ISSUER=https://identity.tisseria.local
export TISSERIA_INTERNAL_JWT_ACCESS_TTL=900
```

En prod / Vault, on peut aussi passer le PEM inline via
`TISSERIA_INTERNAL_JWT_SIGNING_PRIVATE_KEY` (prioritaire sur le fichier).

Le backend produit utilise la clé publique via le JWKS de la gateway :

```bash
export TISSERIA_INTERNAL_JWT_ISSUER=https://identity.tisseria.local
export TISSERIA_INTERNAL_JWT_JWKS_URI=http://api.tisseria.com:8888/.well-known/jwks.json
```

Ne jamais donner `TISSERIA_INTERNAL_JWT_SIGNING_PRIVATE_KEY` au backend.

### Backoffice — effective access

Après login, le backoffice utilise **deux jetons** :

| Écran | Token envoyé par le navigateur | Route gateway |
| --- | --- | --- |
| Effective access | **Cognito** (session login) | `/access/context/me/local` |
| JWT plateforme + catalog | **Cognito** → mint gateway | `/dev/internal-jwt/preview` et `/api/v1/...` |

Le JWT Tisseria n'est jamais stocké dans le navigateur : il est minté à la gateway (aperçu dev
`GET /dev/internal-jwt/preview`, profil gateway `local` uniquement).

En profil IAM `local`, un catalogue démo + provisionnement identité/membership est appliqué
automatiquement au premier appel (tenant `local`, rôle `BACKOFFICE_DEMO`).

## 4. Démarrage

Terminal IAM :

```bash
cd tisseria-iam-service
export TISSERIA_COGNITO_TISSERIA_HUMAN_CLIENT_SECRET='...'
export TISSERIA_COGNITO_TISSERIA_MACHINE_CLIENT_SECRET='...'
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

Terminal Gateway :

```bash
cd tisseria-api-gateway
export TISSERIA_COGNITO_TISSERIA_MACHINE_CLIENT_SECRET='...'
export TISSERIA_INTERNAL_JWT_MINT_ENABLED=true
export TISSERIA_INTERNAL_JWT_ISSUER=https://identity.tisseria.local
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

Terminal backend produit :

```bash
cd tisseria-security-catalog
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

## 5. mTLS

Le mTLS n'est pas nécessaire pour tester `/auth` et `/access`.
Il devient nécessaire quand les backends passent en HTTPS.

Les variables attendues par le profil `mtls` sont :

```bash
export TISSERIA_MTLS_CLIENT_CERTIFICATE="$(cat .local-secrets/mtls/gateway-client.crt)"
export TISSERIA_MTLS_CLIENT_PRIVATE_KEY="$(cat .local-secrets/mtls/gateway-client.key)"
export TISSERIA_MTLS_CA_CERTIFICATE="$(cat .local-secrets/mtls/product-ca.crt)"
mvn spring-boot:run -Dspring-boot.run.profiles=local,mtls
```

Ces certificats doivent être émis par une CA locale de développement et le
backend doit exiger le certificat client. Ils ne doivent pas être réutilisés
en production.

Génération minimale d'une CA et d'un certificat client :

```bash
mkdir -p .local-secrets/mtls
cd .local-secrets/mtls

openssl genrsa -out product-ca.key 4096
openssl req -x509 -new -nodes -key product-ca.key \
  -sha256 -days 365 -out product-ca.crt \
  -subj "/CN=Tisseria Local Product CA"

openssl genrsa -out gateway-client.key 2048
openssl req -new -key gateway-client.key -out gateway-client.csr \
  -subj "/CN=tisseria-api-gateway"
openssl x509 -req -in gateway-client.csr \
  -CA product-ca.crt -CAkey product-ca.key -CAcreateserial \
  -out gateway-client.crt -days 365 -sha256
```

Le certificat serveur du backend doit aussi être signé par `product-ca.crt`.
Le backend doit vérifier cette CA et imposer `clientAuth` pour accepter la
connexion de la gateway.

## 6. Contrôles

```bash
curl -s http://api.tisseria.com:8888/actuator/health | jq .
curl -s http://api.tisseria.com:8888/.well-known/jwks.json | jq .
```

La clé privée, les secrets Cognito et les certificats restent hors Git.
