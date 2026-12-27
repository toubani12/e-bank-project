#!/usr/bin/env bash
# Deploie E-Bank dans l'environnement Azure Container Apps de badhacker.
# A lancer dans Azure Cloud Shell (Bash) ou apres "az login".
#
#   ./deploy.sh          cree ou met a jour l'application
#   ./deploy.sh stop     l'arrete : plus rien n'est facture
#   ./deploy.sh start    la relance, avec des donnees vierges
#
# 4 vCPU et 8 Gio : le quota gratuit mensuel couvre environ 12 heures de fonctionnement.
set -euo pipefail

RG=${RG:-badhacker}
ENVIRONMENT=${ENVIRONMENT:-badhacker-std-env}
APP=${APP:-ebank}
FRONT_URL=${FRONT_URL:-https://ebank-toubani.vercel.app}
GITHUB_USER=${GITHUB_USER:-toubani12}
IMAGES=${IMAGES:-ghcr.io/toubani12/e-bank-project}
TAG=${TAG:-latest}

ask() { # ask VAR "question" : lit un secret sans l'afficher, sauf si VAR est deja definie
  if [ -z "${!1+x}" ]; then read -rsp "$2: " "$1"; echo; fi
}

power() {
  local id
  id=$(az containerapp show -g "$RG" -n "$APP" --query id -o tsv)
  az rest --method post --url "https://management.azure.com$id/$1?api-version=2024-03-01" -o none
}

case "${1:-deploy}" in
  start | stop) power "$1"; echo "$1 demande"; exit ;;
  deploy) ;;
  *) echo "Usage : $0 [start|stop]" >&2; exit 1 ;;
esac

ask GHCR_TOKEN "Jeton GitHub classic, droit read:packages uniquement"
ask TELEGRAM_BOT_TOKEN "Jeton du bot Telegram (vide : bot inactif)"
TELEGRAM_BOT_USERNAME=${TELEGRAM_BOT_USERNAME:-}

ENV_ID=$(az containerapp env show -g "$RG" -n "$ENVIRONMENT" --query id -o tsv)
DOMAIN=$(az containerapp env show -g "$RG" -n "$ENVIRONMENT" --query properties.defaultDomain -o tsv)
URL="https://$APP.$DOMAIN"
KC_ADMIN_PASSWORD=$(openssl rand -hex 24)
BOT_SECRET=$(openssl rand -hex 24)

spec=$(mktemp)
trap 'rm -f "$spec"' EXIT
cat > "$spec" <<YAML
properties:
  managedEnvironmentId: $ENV_ID
  configuration:
    activeRevisionsMode: Single
    ingress: {external: true, targetPort: 9080, transport: auto}
    registries:
      - {server: ghcr.io, username: "$GITHUB_USER", passwordSecretRef: ghcr-token}
    secrets:
      - {name: ghcr-token, value: "$GHCR_TOKEN"}
      - {name: telegram-token, value: "${TELEGRAM_BOT_TOKEN:-none}"}
      - {name: kc-admin, value: "$KC_ADMIN_PASSWORD"}
      - {name: bot-secret, value: "$BOT_SECRET"}
  template:
    revisionSuffix: r$(date +%s)
    # Kafka, PostgreSQL et le bot n'acceptent qu'une seule instance
    scale: {minReplicas: 1, maxReplicas: 1}
    containers:
      - name: backend
        image: $IMAGES/backend:$TAG
        resources: {cpu: 2.25, memory: 4.5Gi}
        env:
          - {name: KEYCLOAK_URL, value: "$URL"}
          - {name: KEYCLOAK_INTERNAL_URL, value: "http://localhost:8190"}
          - {name: CREDIT_DB_URL, value: "jdbc:postgresql://localhost:5432/credit_db"}
          - {name: NOTIFICATION_DB_URL, value: "jdbc:postgresql://localhost:5432/notification_db"}
          - {name: AUDIT_DB_URL, value: "jdbc:postgresql://localhost:5432/audit_db"}
          - {name: TELEGRAM_BOT_USERNAME, value: "$TELEGRAM_BOT_USERNAME"}
$([ -z "$TELEGRAM_BOT_TOKEN" ] || echo '          - {name: TELEGRAM_BOT_TOKEN, secretRef: telegram-token}')
          - {name: TELEGRAM_BOT_CLIENT_SECRET, secretRef: bot-secret}
        probes:
          - type: Startup
            tcpSocket: {port: 9080}
            periodSeconds: 30
            failureThreshold: 10
          - type: Liveness
            tcpSocket: {port: 9080}
            periodSeconds: 30
      - name: keycloak
        image: $IMAGES/keycloak:$TAG
        resources: {cpu: 1.0, memory: 2.0Gi}
        env:
          - {name: KC_HOSTNAME, value: "$URL"}
          - {name: KC_HTTP_ENABLED, value: "true"}
          - {name: KC_HTTP_PORT, value: "8190"}
          - {name: KC_BOOTSTRAP_ADMIN_USERNAME, value: admin}
          - {name: KC_BOOTSTRAP_ADMIN_PASSWORD, secretRef: kc-admin}
          - {name: EBANK_FRONT_URL, value: "$FRONT_URL"}
          - {name: TELEGRAM_BOT_CLIENT_SECRET, secretRef: bot-secret}
      - name: kafka
        image: docker.io/apache/kafka:3.9.1
        resources: {cpu: 0.5, memory: 1.0Gi}
        env:
          - {name: KAFKA_NODE_ID, value: "1"}
          - {name: KAFKA_PROCESS_ROLES, value: "broker,controller"}
          - {name: KAFKA_CONTROLLER_QUORUM_VOTERS, value: "1@localhost:9093"}
          - {name: KAFKA_LISTENERS, value: "HOST://localhost:9094,CONTROLLER://localhost:9093"}
          - {name: KAFKA_ADVERTISED_LISTENERS, value: "HOST://localhost:9094"}
          - {name: KAFKA_LISTENER_SECURITY_PROTOCOL_MAP, value: "CONTROLLER:PLAINTEXT,HOST:PLAINTEXT"}
          - {name: KAFKA_INTER_BROKER_LISTENER_NAME, value: HOST}
          - {name: KAFKA_CONTROLLER_LISTENER_NAMES, value: CONTROLLER}
          - {name: KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR, value: "1"}
          - {name: KAFKA_AUTO_CREATE_TOPICS_ENABLE, value: "false"}
          - {name: KAFKA_HEAP_OPTS, value: "-Xmx400m"}
      - name: postgres
        image: $IMAGES/postgres:$TAG
        resources: {cpu: 0.25, memory: 0.5Gi}
        env:
          - {name: POSTGRES_USER, value: ebank}
          - {name: POSTGRES_PASSWORD, value: ebank}
YAML

if az containerapp show -g "$RG" -n "$APP" -o none 2>/dev/null; then
  az containerapp update -g "$RG" -n "$APP" --yaml "$spec" -o none
  power start 2>/dev/null || true
else
  az containerapp create -g "$RG" -n "$APP" --environment "$ENV_ID" --yaml "$spec" -o none
fi

echo "Demarrage de $URL (3 a 5 minutes)..."
for _ in $(seq 60); do
  # 401 = gateway, credit-service et Keycloak repondent, et le jeton est bien exige
  code=$(curl -s -m 20 -o /dev/null -w '%{http_code}' "$URL/credit-requests/mine" || true)
  realm=$(curl -s -m 20 -o /dev/null -w '%{http_code}' "$URL/realms/ebank-realm" || true)
  [ "$code" = 401 ] && [ "$realm" = 200 ] && { echo "Pret : $URL"; exit; }
  sleep 10
done
echo "Pas encore pret. Journaux : az containerapp logs show -g $RG -n $APP --container backend --tail 100" >&2
exit 1
