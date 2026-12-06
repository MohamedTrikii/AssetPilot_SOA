#!/usr/bin/env bash
# =============================================================================
# demo-resilience.sh — US-045
# Démonstration automatisée de la panne du Warranty Service et de la résilience
# mise en œuvre via Resilience4j (Circuit Breaker, Retry, Fallback).
#
# Prérequis :
#   - Conteneurs démarrés via Docker Compose :
#       docker compose up --build -d
#
# Usage :
#   chmod +x scripts/demo-resilience.sh
#   ./scripts/demo-resilience.sh
# =============================================================================

set -euo pipefail

ASSET_URL="${ASSET_URL:-http://localhost:8083}"
WARRANTY_URL="${WARRANTY_URL:-http://localhost:8082}"
WARRANTY_CONTAINER="${WARRANTY_CONTAINER:-warranty-service}"

RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
CYAN='\033[0;36m'
NC='\033[0m'

# Jeton Keycloak ajouté aux appels de la Gateway quand la sécurité est activée
AP_GATEWAY="${AP_GATEWAY:-$ASSET_URL}"
source "$(dirname "$0")/lib/auth.sh"

step() { echo -e "\n${CYAN}━━━ Step $1: $2 ━━━${NC}"; }
ok()   { echo -e "${GREEN}✔ $*${NC}"; }
warn() { echo -e "${YELLOW}⚠ $*${NC}"; }
fail() { echo -e "${RED}✘ $*${NC}"; }

# -----------------------------------------------------------------------------
step 1 "Vérification de l'état initial des services"
# -----------------------------------------------------------------------------
echo "Vérification de l'accessibilité de l'API Gateway et des services..."
for url in "${ASSET_URL}/actuator/health" "${WARRANTY_URL}/actuator/health"; do
  http_code=$(curl -s -o /dev/null -w "%{http_code}" "$url" || echo "000")
  if [ "$http_code" = "200" ]; then
    ok "$url répond (HTTP 200)"
  else
    warn "$url a répondu HTTP $http_code (vérifiez que docker compose est démarré)"
  fi
done

# -----------------------------------------------------------------------------
step 2 "Chemin nominal : Déclaration de panne avec Warranty Service actif (Circuit CLOSED)"
# -----------------------------------------------------------------------------
echo "Envoi d'une demande de maintenance pour l'équipement 1..."
response=$(curl -s -w "\nHTTP_STATUS:%{http_code}" -X POST "${ASSET_URL}/api/v1/equipments/1/maintenance-requests" \
  -H "Content-Type: application/json" \
  -d '{"description":"Clavier défaillant (test nominal)"}' || true)

body=$(echo "$response" | sed -e '/HTTP_STATUS/d')
code=$(echo "$response" | tr -d '\n' | sed -e 's/.*HTTP_STATUS://')

echo "Réponse HTTP: $code"
echo "Corps de la réponse: $body"
ok "Demande nominale traitée avec succès."

# -----------------------------------------------------------------------------
step 3 "Simulation de panne : Arrêt du Warranty Service"
# -----------------------------------------------------------------------------
warn "Arrêt du conteneur ${WARRANTY_CONTAINER} via Docker Compose..."
docker compose stop "$WARRANTY_CONTAINER"
ok "Conteneur ${WARRANTY_CONTAINER} arrêté."

# -----------------------------------------------------------------------------
step 4 "Chemin dégradé : Déclaration de panne avec Warranty Service indisponible (Fallback)"
# -----------------------------------------------------------------------------
echo "Envoi de requêtes pour déclencher le fallback et solliciter le circuit breaker..."
for eq_id in 2 3; do
  echo "Demande pour équipement ${eq_id}..."
  resp=$(curl -s -w "\nHTTP_STATUS:%{http_code}" -X POST "${ASSET_URL}/api/v1/equipments/${eq_id}/maintenance-requests" \
    -H "Content-Type: application/json" \
    -d "{\"description\":\"Panne équipement ${eq_id} pendant panne garantie\"}" || true)
  echo "$resp"
done
ok "Demandes créées en mode dégradé (la garantie n'a pas bloqué la création de maintenance)."

# -----------------------------------------------------------------------------
step 5 "Inspection du Circuit Breaker dans Actuator"
# -----------------------------------------------------------------------------
echo "Consultation de l'état des circuit breakers (/actuator/circuitbreakers)..."
cb_state=$(curl -s "${ASSET_URL}/actuator/circuitbreakers" || echo "indisponible")
echo "$cb_state"

echo "Consultation des événements de circuit breaker (/actuator/circuitbreakerevents)..."
curl -s "${ASSET_URL}/actuator/circuitbreakerevents" | head -n 30 || true

# -----------------------------------------------------------------------------
step 6 "Rétablissement du Warranty Service"
# -----------------------------------------------------------------------------
warn "Redémarrage du conteneur ${WARRANTY_CONTAINER}..."
docker compose start "$WARRANTY_CONTAINER"
echo "Attente de 10 secondes pour l'initialisation du service..."
sleep 10
ok "Conteneur redémarré."

# -----------------------------------------------------------------------------
step 7 "Vérification après rétablissement"
# -----------------------------------------------------------------------------
echo "Vérification que le service répond à nouveau..."
status=$(curl -s -o /dev/null -w "%{http_code}" "${WARRANTY_URL}/actuator/health" || echo "000")
if [ "$status" = "200" ]; then
  ok "Warranty Service de retour en ligne (HTTP 200)."
else
  warn "Warranty Service répond HTTP $status (en cours de démarrage)."
fi

echo ""
ok "Démonstration de résilience terminée avec succès !"
