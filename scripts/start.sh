#!/usr/bin/env bash
# =====================================================================
#  AssetPilot - lancement (Linux / macOS / Git Bash)
#    ./scripts/start.sh docker   -> docker compose up --build
#    ./scripts/start.sh local    -> services Maven + frontend en arriere-plan (logs dans logs/)
#    ./scripts/start.sh stop     -> arret des services locaux lances par ce script
# =====================================================================
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
MODE="${1:-docker}"
LOGS="$ROOT/logs"

wait_healthy() { # $1=nom $2=url
  printf '    attente de %s' "$1"
  for _ in $(seq 1 80); do
    if curl -fs -m 3 "$2" | grep -q '"status":"UP"'; then echo " [OK]"; return 0; fi
    printf '.'; sleep 3
  done
  echo " [ECHEC] voir les logs"; return 1
}

check_frontend() {
  command -v node >/dev/null && command -v npm >/dev/null \
    || { echo "Node.js et npm sont requis pour lancer le frontend."; exit 1; }
  [ -f "$ROOT/frontend/node_modules/vite/bin/vite.js" ] \
    || { echo 'Dependances du frontend absentes : executez "cd frontend && npm ci".'; exit 1; }
}

start_frontend() {
  mkdir -p "$LOGS"
  (cd "$ROOT/frontend" && nohup npm run dev > "$LOGS/frontend.log" 2>&1 & echo $! > "$LOGS/frontend.pid")
  printf '    attente du frontend'
  for _ in $(seq 1 45); do
    if curl -fs -m 3 -o /dev/null http://localhost:5173; then echo " [OK]"; return 0; fi
    printf '.'; sleep 2
  done
  echo " [ECHEC] voir logs/frontend.log"; return 1
}

summary() {
  cat <<'EOF'

=====================================================================
  AssetPilot est demarre
  Frontend      http://localhost:5173
  API Gateway   http://localhost:8083
  Swagger UI    http://localhost:8083/swagger-ui.html
  WSDL          http://localhost:8083/ws/warranties.wsdl
  gRPC          localhost:9090 (Maintenance) / localhost:9092 (Notification)
  RabbitMQ      http://localhost:15672 (mode docker)
  Keycloak      http://localhost:8180 (mode docker ; connexion exigée, SECURITY_ENABLED=false pour la couper)
  Postman       postman/AssetPilot.postman_collection.json
=====================================================================
EOF
}

case "$MODE" in
  docker)
    check_frontend
    cd "$ROOT"
    docker compose up --build -d
    wait_healthy warranty-service    http://localhost:8082/actuator/health
    wait_healthy maintenance-service http://localhost:8084/actuator/health
    wait_healthy notification-service http://localhost:8085/actuator/health
    wait_healthy asset-service       http://localhost:8081/actuator/health
    wait_healthy gateway             http://localhost:8083/actuator/health
    start_frontend
    summary
    ;;
  local)
    check_frontend
    mkdir -p "$LOGS"
    start() { # $1=service
      (cd "$ROOT/$1" && nohup mvn -B spring-boot:run > "$LOGS/$1.log" 2>&1 & echo $! > "$LOGS/$1.pid")
      echo "    $1 lance (logs : logs/$1.log)"
    }
    # Sans Docker, pas de RabbitMQ : les evenements sont desactives (EVENTS_ENABLED=false par defaut)
    start warranty-service; start maintenance-service; start notification-service
    wait_healthy warranty-service    http://localhost:8082/actuator/health
    wait_healthy maintenance-service http://localhost:8084/actuator/health
    wait_healthy notification-service http://localhost:8085/actuator/health
    start asset-service
    wait_healthy asset-service       http://localhost:8081/actuator/health
    start gateway
    wait_healthy gateway             http://localhost:8083/actuator/health
    start_frontend
    summary
    ;;
  stop)
    (cd "$ROOT" && docker compose down 2>/dev/null) || true
    for f in "$LOGS"/*.pid; do
      [ -f "$f" ] || continue
      pkill -P "$(cat "$f")" 2>/dev/null || true
      kill "$(cat "$f")" 2>/dev/null || true
      rm -f "$f"
    done
    echo "AssetPilot est arrete."
    ;;
  *)
    echo "Usage : $0 [docker|local|stop]"; exit 1 ;;
esac
