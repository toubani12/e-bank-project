#!/bin/bash
# Republie a l'identique l'evenement de decision d'une demande, pour verifier l'absence de doublon.
# scripts/replay.sh CR-20261227-XXXXXXXX
cd "$(dirname "$0")/.."
[ -n "$1" ] || { echo "Usage : $0 REFERENCE" >&2; exit 1; }
kafka() { docker compose exec -T kafka "/opt/kafka/bin/kafka-console-$1.sh" --bootstrap-server localhost:9092 --topic credit-events "${@:2}"; }
decisions() {
  kafka consumer --from-beginning --timeout-ms 6000 --property print.key=true --property key.separator='|' 2>/dev/null |
    grep "^$1|.*CREDIT_REQUEST_DECIDED"
}
event=$(decisions "$1" | head -1)
[ -n "$event" ] || { echo "Aucune decision publiee pour $1" >&2; exit 1; }
echo "$event" | kafka producer --property parse.key=true --property key.separator='|'
echo "eventId : $(echo "$event" | sed 's/.*"eventId":"\([^"]*\)".*/\1/')"
echo "Evenement present $(decisions "$1" | wc -l | tr -d ' ') fois dans le topic credit-events"
