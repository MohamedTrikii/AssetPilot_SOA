#!/usr/bin/env bash
# =============================================================================
# run-api-tests.sh — US-050
# Exécute la collection Postman AssetPilot via Newman.
#
# Prérequis :
#   - Node.js et npm installés
#   - Tous les services démarrés (docker compose up -d)
#
# Usage :
#   chmod +x scripts/run-api-tests.sh
#   ./scripts/run-api-tests.sh
#   ./scripts/run-api-tests.sh --base-url http://localhost:8083
# =============================================================================

set -euo pipefail

# Default configuration
BASE_URL="${BASE_URL:-http://localhost:8083}"
WARRANTY_URL="${WARRANTY_URL:-http://localhost:8082}"
COLLECTION="${COLLECTION:-postman/AssetPilot.postman_collection.json}"
WARRANTY_COLLECTION="${WARRANTY_COLLECTION:-warranty-service/postman/AssetPilot_Warranty_Service.postman_collection.json}"
REPORTER="${REPORTER:-cli}"
EXPORT_RESULTS="${EXPORT_RESULTS:-false}"
RESULTS_DIR="target/newman"

# Parse arguments
while [[ $# -gt 0 ]]; do
  case "$1" in
    --base-url)      BASE_URL="$2";       shift 2 ;;
    --warranty-url)  WARRANTY_URL="$2";   shift 2 ;;
    --reporter)      REPORTER="$2";       shift 2 ;;
    --export)        EXPORT_RESULTS=true; shift   ;;
    *) echo "Option inconnue : $1"; exit 1 ;;
  esac
done

RED='\033[0;31m'; GREEN='\033[0;32m'; CYAN='\033[0;36m'; NC='\033[0m'
step() { echo -e "\n${CYAN}━━━ $* ━━━${NC}"; }
ok()   { echo -e "${GREEN}✔ $*${NC}"; }
fail() { echo -e "${RED}✘ $*${NC}"; }

# Ensure Newman is available
if ! command -v newman &>/dev/null; then
  echo "Newman introuvable, utilisation de npx..."
  NEWMAN="npx newman"
else
  NEWMAN="newman"
fi

EXTRA_ARGS=""
if [ "$EXPORT_RESULTS" = "true" ]; then
  mkdir -p "$RESULTS_DIR"
  EXTRA_ARGS="--reporters $REPORTER,junit --reporter-junit-export $RESULTS_DIR/results.xml"
fi

EXIT_CODE=0

# =============================================================================
step "1 — Tests Asset Service (REST / OpenAPI)"
# =============================================================================
if [ -f "$COLLECTION" ]; then
  $NEWMAN run "$COLLECTION" \
    --env-var "baseUrl=$BASE_URL" \
    --env-var "warrantyUrl=$WARRANTY_URL" \
    $EXTRA_ARGS \
    || EXIT_CODE=$?
  if [ $EXIT_CODE -eq 0 ]; then ok "Asset Service collection : PASS"; else fail "Asset Service collection : FAIL"; fi
else
  echo "Collection introuvable : $COLLECTION (ignorée)"
fi

# =============================================================================
step "2 — Tests Warranty Service (SOAP)"
# =============================================================================
if [ -f "$WARRANTY_COLLECTION" ]; then
  $NEWMAN run "$WARRANTY_COLLECTION" \
    --env-var "warrantyBaseUrl=$WARRANTY_URL" \
    $EXTRA_ARGS \
    || EXIT_CODE=$?
  if [ $EXIT_CODE -eq 0 ]; then ok "Warranty Service collection : PASS"; else fail "Warranty Service collection : FAIL"; fi
else
  echo "Collection introuvable : $WARRANTY_COLLECTION (ignorée)"
fi

echo ""
if [ $EXIT_CODE -eq 0 ]; then
  ok "=== Tous les tests Newman ont réussi ==="
else
  fail "=== Des tests Newman ont échoué (code $EXIT_CODE) ==="
fi

exit $EXIT_CODE
