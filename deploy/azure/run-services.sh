#!/bin/bash
# Lance les services dans le conteneur. Si l'un s'arrete, le conteneur s'arrete et Azure le relance.
# les valeurs par defaut de config-repo sont publiques : elles ne servent qu'en local
for name in KEYCLOAK_URL DB_USER DB_PASSWORD CUSTOMER_DB_URL ACCOUNT_DB_URL CREDIT_DB_URL NOTIFICATION_DB_URL AUDIT_DB_URL \
  SIGNUP_OTP_SECRET CUSTOMER_SERVICE_CLIENT_SECRET TELEGRAM_BOT_CLIENT_SECRET; do
  [ -n "${!name:-}" ] || { echo "Variable obligatoire absente : $name" >&2; exit 1; }
done
# X-Forwarded-* n'est accepte que depuis le proxy Azure (adresses privees) ; sinon la gateway retire ces en-tetes
export SPRING_CLOUD_GATEWAY_SERVER_WEBFLUX_TRUSTEDPROXIES='(127|10)\..*|100\.(6[4-9]|[7-9][0-9]|1[01][0-9]|12[0-7])\..*|172\.(1[6-9]|2[0-9]|3[01])\..*|192\.168\..*'

run() {
  for name in "$@"; do
    java -Xmx160m -Xss512k -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -jar "$name-service-1.0.0.jar" &
  done
}
wait_port() {
  until (exec 3<>"/dev/tcp/localhost/$1") 2>/dev/null; do sleep 1; done
}
trap 'kill $(jobs -p)' TERM INT

# demarrage par etapes : tout lancer d'un coup depasse les CPU disponibles
run discovery config gateway
wait_port 9061
wait_port 9088
run customer account credit notification audit telegram-bot
wait -n
exit 1
