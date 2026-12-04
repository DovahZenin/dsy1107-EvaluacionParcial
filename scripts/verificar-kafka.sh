#!/usr/bin/env bash
# ---------------------------------------------------------------------------
# Verificacion del cluster Kafka de la Evaluacion Parcial N° 5.
#
# Comprueba, sin instalar nada fuera de Docker:
#   1. que los brokers respondan,
#   2. que existan los topicos de la topologia y sus particiones/replicas,
#   3. que los consumer groups esten activos y con lag 0,
#   4. que un evento de prueba recorra el flujo completo.
#
# Uso:
#   ./scripts/verificar-kafka.sh
#
# Requiere: docker compose -f docker-compose.kafka.yml up -d
#           (opcional) analitica-service escuchando en localhost:8084
# ---------------------------------------------------------------------------
set -euo pipefail

CONTENEDOR="${KAFKA_CONTENEDOR:-dsy1107-kafka-1}"
BROKER="${KAFKA_BROKER:-kafka-1:19092}"
TOPICO_EVENTOS="${TOPICO_EVENTOS:-solicitudes.eventos}"
TOPICO_ANALITICA="${TOPICO_ANALITICA:-solicitudes.analitica}"
TOPICO_DLT="${TOPICO_DLT:-solicitudes.eventos.DLT}"
ANALITICA_URL="${ANALITICA_URL:-http://localhost:8084}"

kafka() {
  docker exec -i "$CONTENEDOR" "$@"
}

echo "== 1. Brokers =="
kafka kafka-broker-api-versions --bootstrap-server "$BROKER" \
  | sed -n 's/.*id: \([0-9]*\).*/broker \1 OK/p' | sort -u

echo
echo "== 2. Topicos =="
kafka kafka-topics --bootstrap-server "$BROKER" --list

for topico in "$TOPICO_EVENTOS" "$TOPICO_ANALITICA" "$TOPICO_DLT"; do
  echo
  echo "--- $topico ---"
  kafka kafka-topics --bootstrap-server "$BROKER" --describe --topic "$topico" \
    || echo "AVISO: el topico $topico no existe todavia"
done

echo
echo "== 3. Consumer groups (lag) =="
kafka kafka-consumer-groups --bootstrap-server "$BROKER" --all-groups --describe \
  || echo "AVISO: aun no hay consumer groups (levanta los servicios)"

echo
echo "== 4. Evento de prueba =="
ID="$(date +%s)"
EVENTO=$(cat <<JSON
42|{"eventId":"verificacion-$ID","evento":"solicitud.creada","solicitudId":$ID,"tipo":"VACACIONES","estado":"PENDIENTE","usuarioId":"verificador","descripcion":"evento de verificacion","comentarioAprobador":null,"timestamp":"$(date -u +%Y-%m-%dT%H:%M:%SZ)","version":1}
JSON
)

# Si analitica-service esta arriba, se usa su endpoint (valida el camino real).
if curl -fsS -X POST "$ANALITICA_URL/api/analitica/simular?tipo=VACACIONES&usuarioId=verificador" >/dev/null 2>&1; then
  echo "Evento publicado via POST $ANALITICA_URL/api/analitica/simular"
else
  echo "analitica-service no responde; publicando directo en $TOPICO_EVENTOS"
  printf '%s\n' "$EVENTO" \
    | kafka kafka-console-producer --bootstrap-server "$BROKER" \
        --topic "$TOPICO_EVENTOS" \
        --property parse.key=true --property key.separator='|'
fi

sleep 5

echo
echo "== 5. Estado final de los grupos =="
kafka kafka-consumer-groups --bootstrap-server "$BROKER" --all-groups --describe \
  || true

echo
echo "Listo. Si el lag quedo en 0, el flujo Kafka esta sano."
echo "Consola web: http://localhost:8089"
