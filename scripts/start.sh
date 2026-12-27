#!/bin/bash
# Lance l'infrastructure Docker puis les services Java en arriere-plan. Journaux : .run-local/<service>.log
# scripts/start.sh            : tout
# scripts/start.sh <service>  : un seul service
set -e
cd "$(dirname "$0")/.."
mkdir -p .run-local

run() {
  local pid=.run-local/$1.pid
  if [ -f "$pid" ] && kill -0 "$(cat "$pid")" 2>/dev/null; then echo "$1 deja lance"; return; fi
  nohup java -Xmx256m -jar "$1/target/$1-1.0.0.jar" > ".run-local/$1.log" 2>&1 < /dev/null &
  echo $! > "$pid"
  echo "$1 lance"
}

if [ -n "$1" ]; then run "$1"; exit; fi

docker compose up -d --wait postgres
# un volume cree avant l'ajout d'une base ne rejoue pas init.sql
docker compose exec -T postgres psql -q -U ebank -d postgres < docker/postgres/init.sql
docker compose up -d --wait
[ -f telegram-bot-service/target/telegram-bot-service-1.0.0.jar ] || mvn -q package
for s in discovery config customer account credit notification audit telegram-bot gateway; do run "$s-service"; done
echo "Pret dans une minute environ. Front : cd front-end && npm ci && npm start"
