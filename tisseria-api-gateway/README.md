# Tisseria API Gateway

Gateway Tisseria basée sur **Spring Cloud Gateway Server MVC** (servlet, pas WebFlux).

- Checklist : [`docs/IMPLEMENTATION-CHECKLIST.md`](docs/IMPLEMENTATION-CHECKLIST.md)
- Guide local (hosts, clés JWT, ordre de démarrage) : [`docs/LOCAL-SETUP.md`](docs/LOCAL-SETUP.md)

## Rôle

| Préfixe / host | Comportement |
| --- | --- |
| `/auth/**`, `/access/**` | Proxy vers IAM (Cognito Bearer inchangé) |
| `api.tisseria.com` ou `escalia.api.tisseria.com` + `/v1/products/permissions` | Catalogue produit sélectionné par le host |
| `api.tisseria.com` + `/api/**` | Valide Cognito, mint JWT interne Tisseria, route vers backend `tisseria` |
| `escalia.api.tisseria.com` + `/api/**` | Idem pour le produit `escalia` |

Routage produit par **Host** (`TrustedHostProductResolver`), pas de liste statique de produits : le registre IAM `clientId → productId` fait foi.

Sur `/api/**` : échange Cognito → JWT RSA signé (`tisseria-iam-lib`), JWKS public sur `/.well-known/jwks.json`, contrôle révocation IAM (fail-closed configurable).

## Développement local

### Prérequis

```text
127.0.0.1 api.tisseria.com
127.0.0.1 escalia.api.tisseria.com
```

Ports usuels : IAM `8081`, gateway `8888`, security-catalog `8080`.

### Clé de signature JWT interne

```bash
./docs/generate-local-jwt-keys.sh   # depuis tisseria-api-gateway
```

Le profil `local` charge la clé via :

```text
file:.local-secrets/tisseria-internal-jwt-private.pem
```

(surcharge : `TISSERIA_INTERNAL_JWT_SIGNING_PRIVATE_KEY_LOCATION` ou PEM inline `TISSERIA_INTERNAL_JWT_SIGNING_PRIVATE_KEY`.)

### Démarrage

```bash
cd tisseria-api-gateway
export TISSERIA_COGNITO_TISSERIA_MACHINE_CLIENT_SECRET='...'
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

IAM avec le profil **`local`** et le **même** secret machine (scope `tisseria-iam/gateway-internal`) :

```bash
cd tisseria-iam-service
export TISSERIA_COGNITO_TISSERIA_HUMAN_CLIENT_SECRET='...'
export TISSERIA_COGNITO_TISSERIA_MACHINE_CLIENT_SECRET='...'
mvn spring-boot:run -Dspring-boot.run.profiles=local
```

Backend produit (ex. security-catalog) : JWKS `http://api.tisseria.com:8888/.well-known/jwks.json` — voir `LOCAL-SETUP.md`.

### Contrôles

```bash
curl -s http://api.tisseria.com:8888/actuator/health
curl -s http://api.tisseria.com:8888/.well-known/jwks.json
```

## Variables utiles

| Variable | Rôle |
| --- | --- |
| `TISSERIA_COGNITO_TISSERIA_MACHINE_CLIENT_SECRET` | Token M2M vers IAM interne |
| `TISSERIA_INTERNAL_JWT_SIGNING_PRIVATE_KEY_LOCATION` | Chemin PEM (défaut `file:.local-secrets/...` en `local`) |
| `TISSERIA_PRODUCT_BACKEND_URI` | Backend `tisseria` (défaut local : `http://localhost:8080`) |
| `ESCALIA_PRODUCT_BACKEND_URI` | Backend escalia (défaut : `http://localhost:8092`) |

Contrat JWT plateforme : `tisseria-security-catalog/docs/PRODUCT-JWT-SECURITY.md`.

## Révocation et mTLS

Révocation : `GET /internal/v1/revocations/check` (jeton M2M). Mode local fail-closed par défaut.

mTLS sortant : profil `mtls` + variables PEM — détail dans [`docs/LOCAL-SETUP.md`](docs/LOCAL-SETUP.md) §5.