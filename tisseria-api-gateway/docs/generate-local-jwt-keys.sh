#!/usr/bin/env bash

set -euo pipefail

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
GATEWAY_ROOT="$(cd -- "${SCRIPT_DIR}/.." && pwd)"
SECRETS_DIR="${GATEWAY_ROOT}/.local-secrets"
PRIVATE_KEY="${SECRETS_DIR}/tisseria-internal-jwt-private.pem"
PUBLIC_KEY="${SECRETS_DIR}/tisseria-internal-jwt-public.pem"

mkdir -p "${SECRETS_DIR}"
chmod 700 "${SECRETS_DIR}"

if [[ -e "${PRIVATE_KEY}" || -e "${PUBLIC_KEY}" ]]; then
  echo "Clés déjà présentes dans ${SECRETS_DIR}; aucune clé écrasée." >&2
  exit 1
fi

openssl genrsa \
  -out "${PRIVATE_KEY}" \
  2048

openssl rsa \
  -in "${PRIVATE_KEY}" \
  -pubout \
  -out "${PUBLIC_KEY}"

chmod 600 "${PRIVATE_KEY}"
chmod 644 "${PUBLIC_KEY}"

echo "Clés JWT internes générées :"
echo "  privée : ${PRIVATE_KEY}"
echo "  publique : ${PUBLIC_KEY}"
echo
echo "Démarrer la gateway avec le profil local (cwd = tisseria-api-gateway) :"
echo "  signing-private-key-location: file:.local-secrets/tisseria-internal-jwt-private.pem"
echo "  mvn spring-boot:run -Dspring-boot.run.profiles=local"
