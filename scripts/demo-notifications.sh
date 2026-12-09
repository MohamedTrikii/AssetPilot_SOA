#!/usr/bin/env bash
# =============================================================================
# demo-notifications.sh — US-073
# Démonstration de la résilience des notifications : le Notification Service
# est arrêté, les événements s'accumulent dans RabbitMQ sans être perdus, puis
# ils sont tous livrés dès son redémarrage.
#
# Prérequis :
#   docker compose up --build -d
#
# Usage :
#   ./scripts/demo-notifications.sh
#   COUNT=5 ./scripts/demo-notifications.sh
#   COUNT=20 DELAY=3 HOLD=30 ./scripts/demo-notifications.sh   # trafic étalé, visible dans Grafana
#
# À suivre en direct dans Grafana (http://localhost:3001, tableau « AssetPilot ») :
# panneau « RabbitMQ — messages en attente par file ».
# =============================================================================

set -euo pipefail
cd "$(dirname "$0")/.."

ASSET_URL="${ASSET_URL:-http://localhost:8081}"
RABBIT_API="${RABBIT_API:-http://localhost:15672/api}"
RABBIT_USER="${RABBITMQ_USERNAME:-guest}"
RABBIT_PASS="${RABBITMQ_PASSWORD:-guest}"
QUEUE="${QUEUE:-notification-service.events}"
DLQ="${DLQ:-notification-service.events.dlq}"
SERVICE="${SERVICE:-notification-service}"
COUNT="${COUNT:-3}"
DELAY="${DELAY:-0}"   # secondes entre deux déclarations
HOLD="${HOLD:-0}"     # secondes de panne supplémentaires avant le redémarrage

RED='\033[0;31m'; GREEN='\033[0;32m'; YELLOW='\033[1;33m'; CYAN='\033[0;36m'; NC='\033[0m'
step() { echo -e "\n${CYAN}━━━ Étape $1 : $2 ━━━${NC}"; }
ok()   { echo -e "${GREEN}✔ $*${NC}"; }
warn() { echo -e "${YELLOW}⚠ $*${NC}"; }
fail() { echo -e "${RED}✘ $*${NC}"; exit 1; }

# Nombre de messages d'une file (API de gestion RabbitMQ)
queue_depth() {
  curl -s -u "$RABBIT_USER:$RABBIT_PASS" "$RABBIT_API/queues/%2F/$1" \
    | grep -o '"messages":[0-9]*' | head -1 | cut -d: -f2
}

# Notifications non lues du service IT (relayées par l'Asset Service)
unread_it() {
  curl -s "$ASSET_URL/api/v1/notifications/unread-count?recipient=it-service" \
    | grep -o '"unreadCount":[0-9]*' | cut -d: -f2
}

# Attend qu'une condition shell soit vraie (max $1 secondes)
wait_for() {
  local timeout=$1; shift
  for _ in $(seq "$timeout"); do
    if eval "$@"; then return 0; fi
    sleep 1
  done
  return 1
}

# -----------------------------------------------------------------------------
step 1 "État initial"
# -----------------------------------------------------------------------------
before=$(unread_it || true)
[ -n "$before" ] || fail "Asset Service ou Notification Service injoignable ($ASSET_URL). Lancez docker compose up -d."
depth=$(queue_depth "$QUEUE" || true)
[ -n "$depth" ] || fail "API RabbitMQ injoignable ($RABBIT_API) ou file $QUEUE absente."
ok "Service IT : $before notification(s) non lue(s) · file $QUEUE : $depth message(s)"

# -----------------------------------------------------------------------------
step 2 "Panne : arrêt du Notification Service"
# -----------------------------------------------------------------------------
docker compose stop "$SERVICE" >/dev/null
ok "Conteneur $SERVICE arrêté (plus aucun consommateur sur $QUEUE)."

# -----------------------------------------------------------------------------
step 3 "Déclaration de $COUNT panne(s) pendant la panne"
# -----------------------------------------------------------------------------
for i in $(seq "$COUNT"); do
  # Corps écrit dans un fichier UTF-8 : passé en argument, Git Bash sous Windows abîme les accents
  body=$(mktemp)
  printf '{"description":"Démo US-073 : panne %s pendant l'"'"'arrêt des notifications"}' "$i" > "$body"
  code=$(curl -s -o /dev/null -w "%{http_code}" -X POST "$ASSET_URL/api/v1/equipments/1/maintenance-requests" \
    -H "Content-Type: application/json; charset=utf-8" --data-binary "@$body")
  rm -f "$body"
  [ "$code" = "201" ] && ok "Panne $i déclarée (HTTP 201)" || warn "Panne $i : HTTP $code"
  [ "$DELAY" = "0" ] || sleep "$DELAY"
done
ok "Les déclarations ne dépendent pas du Notification Service : elles réussissent."

# -----------------------------------------------------------------------------
step 4 "Les événements s'accumulent dans RabbitMQ"
# -----------------------------------------------------------------------------
target=$((depth + COUNT))
if wait_for 30 '[ "$(queue_depth "$QUEUE")" -ge "$target" ]'; then
  ok "File $QUEUE : $(queue_depth "$QUEUE") message(s) en attente, aucun n'est perdu."
else
  warn "File $QUEUE : $(queue_depth "$QUEUE") message(s) (attendu : $target)."
fi

# -----------------------------------------------------------------------------
step 5 "Reprise : redémarrage du Notification Service"
# -----------------------------------------------------------------------------
[ "$HOLD" = "0" ] || sleep "$HOLD"
docker compose start "$SERVICE" >/dev/null
if wait_for 120 '[ "$(queue_depth "$QUEUE")" = "0" ]'; then
  ok "File $QUEUE vidée : les messages accumulés ont été consommés."
else
  fail "La file $QUEUE contient encore $(queue_depth "$QUEUE") message(s) après 120 s."
fi

# -----------------------------------------------------------------------------
step 6 "Vérification : notifications livrées"
# -----------------------------------------------------------------------------
wait_for 60 '[ -n "$(unread_it)" ]' || fail "Notification Service pas encore joignable via l'Asset Service."
after=$(unread_it)
delivered=$((after - before))
dead=$(queue_depth "$DLQ" || echo "?")
if [ "$delivered" -ge "$COUNT" ]; then
  ok "Service IT : $after non lue(s) (+$delivered) — les $COUNT notifications ont été livrées après la reprise."
else
  warn "Service IT : $after non lue(s) (+$delivered, attendu +$COUNT)."
fi
echo "DLQ $DLQ : $dead message(s)"
echo -e "\nGrafana : http://localhost:3001 — panneaux « RabbitMQ — messages en attente par file » et « débit et consommateurs »."
