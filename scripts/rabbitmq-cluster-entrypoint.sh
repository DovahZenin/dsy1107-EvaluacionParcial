#!/bin/bash
# ---------------------------------------------------------------------------
# Entrypoint de los nodos del cluster RabbitMQ (docker-compose.rabbitmq-cluster.yml).
#
# Cada nodo arranca su propio broker y, si no es el nodo semilla, se une a
# rabbit@rabbitmq-1. El cookie Erlang se escribe a mano porque el entrypoint
# oficial no se ejecuta cuando se sobreescribe el entrypoint de la imagen.
# ---------------------------------------------------------------------------
set -euo pipefail

COOKIE_FILE=/var/lib/rabbitmq/.erlang.cookie
mkdir -p /var/lib/rabbitmq
echo "${RABBITMQ_ERLANG_COOKIE:?falta RABBITMQ_ERLANG_COOKIE}" > "$COOKIE_FILE"
chmod 400 "$COOKIE_FILE"

rabbitmq-server &
SERVER_PID=$!

trap 'rabbitmqctl stop >/dev/null 2>&1 || true; kill -TERM "$SERVER_PID" 2>/dev/null || true' TERM INT

echo "[cluster] esperando a que arranque ${RABBITMQ_NODENAME:-rabbit}"
for _ in $(seq 1 60); do
  if rabbitmqctl status >/dev/null 2>&1; then break; fi
  sleep 2
done

NODO="${RABBITMQ_NODENAME:-rabbit@$(hostname -s)}"
if [ "$NODO" != "rabbit@rabbitmq-1" ]; then
  echo "[cluster] $NODO se une a rabbit@rabbitmq-1"
  rabbitmqctl stop_app || true
  for _ in $(seq 1 30); do
    if rabbitmqctl join_cluster rabbit@rabbitmq-1; then break; fi
    sleep 2
  done
  rabbitmqctl start_app
fi

echo "[cluster] $NODO operativo"
wait "$SERVER_PID"
