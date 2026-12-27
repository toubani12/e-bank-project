#!/bin/bash
# scripts/stop.sh            : arrete les services et l'infrastructure (les donnees sont gardees)
# scripts/stop.sh <service>  : arrete un seul service
cd "$(dirname "$0")/.."
for pid in .run-local/${1:-*}.pid; do
  [ -f "$pid" ] || continue
  kill "$(cat "$pid")" 2>/dev/null
  while kill -0 "$(cat "$pid")" 2>/dev/null; do sleep 0.5; done
  rm "$pid"
  echo "$(basename "$pid" .pid) arrete"
done
[ -n "$1" ] || docker compose stop
