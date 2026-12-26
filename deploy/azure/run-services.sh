#!/bin/bash
# Lance les services dans le conteneur. Si l'un s'arrete, le conteneur s'arrete et Azure le relance.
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
