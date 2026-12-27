#!/bin/bash
# Demarre Keycloak en ligne. Les valeurs de developpement du realm sont publiques : tout secret absent bloque le demarrage.
set -eu
for name in KC_HOSTNAME KC_DB_URL KC_DB_USERNAME KC_DB_PASSWORD EBANK_FRONT_URL \
  TELEGRAM_BOT_CLIENT_SECRET CUSTOMER_SERVICE_CLIENT_SECRET EBANK_DEMO_PASSWORD; do
  [ -n "${!name:-}" ] || { echo "Variable obligatoire absente : $name" >&2; exit 1; }
done
[ "${#EBANK_DEMO_PASSWORD}" -ge 12 ] || { echo "EBANK_DEMO_PASSWORD : 12 caracteres au moins" >&2; exit 1; }
exec /opt/keycloak/bin/kc.sh start --optimized --import-realm
