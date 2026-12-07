#!/usr/bin/env bash
# =============================================================================
# captures.sh — rapport final (US-034)
# Joue les cas réels décrits dans docs/rapport/RAPPORT.md sur la vraie stack et
# enregistre les preuves dans docs/rapport/captures/ :
#   - *.txt : sorties terminal (requêtes et réponses HTTP / SOAP)
#   - *.png : captures d'écran (Grafana, Jaeger, MailHog, Swagger) via Chrome headless
#
# Prérequis : Docker démarré, Chrome ou Edge installé, Node 18+.
# Usage (Git Bash ou Linux/macOS) :
#   ./scripts/rapport/captures.sh            # démarre la stack si besoin, joue tous les cas
#   SKIP_UP=1 ./scripts/rapport/captures.sh  # stack déjà démarrée
# =============================================================================
set -uo pipefail
cd "$(dirname "$0")/../.."

OUT=docs/rapport/captures
GW="${GW:-http://localhost:8083}"          # API Gateway : toutes les démos passent par elle
ASSET="${ASSET:-http://localhost:8081}"    # Actuator de l'Asset Service (circuit breakers)
GRAFANA="${GRAFANA:-http://localhost:3001}"
DASH="assetpilot-overview"
COMPOSE=(docker compose -f docker-compose.yml -f scripts/rapport/docker-compose.captures.yml)
mkdir -p "$OUT"

CYAN='\033[0;36m'; GREEN='\033[0;32m'; YELLOW='\033[1;33m'; NC='\033[0m'
step() { echo -e "\n${CYAN}━━━ $* ━━━${NC}"; }
ok()   { echo -e "${GREEN}✔ $*${NC}"; }
warn() { echo -e "${YELLOW}⚠ $*${NC}"; }

# Jeton Keycloak ajouté aux appels de la Gateway quand la sécurité est activée
source scripts/lib/auth.sh

# Corps JSON envoyés depuis un fichier UTF-8 : passés en argument (-d), Windows abîme les accents
curl() {
  local args=()
  while [ $# -gt 0 ]; do
    if [ "$1" = "-d" ]; then printf "%s" "$2" > "$OUT/.body.json"; args+=(--data-binary "@$OUT/.body.json"); shift 2
    else args+=("$1"); shift; fi
  done
  ap_curl "${args[@]}"
}

# ---------------------------------------------------------------- navigateur
CHROME="${CHROME:-}"
for c in "/c/Program Files/Google/Chrome/Application/chrome.exe" \
         "/c/Program Files (x86)/Microsoft/Edge/Application/msedge.exe" \
         "$(command -v google-chrome 2>/dev/null)" "$(command -v chromium 2>/dev/null)" \
         "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"; do
  [ -z "$CHROME" ] && [ -n "$c" ] && [ -x "$c" ] && CHROME="$c"
done
[ -n "$CHROME" ] || warn "Chrome/Edge introuvable : seules les sorties terminal seront produites."

winpath() { command -v cygpath >/dev/null && cygpath -w "$1" || echo "$PWD/$1"; }

# shot <fichier.png> <url> [largeur] [hauteur]
shot() { # <fichier.png> <url> [largeur] [hauteur] [attente ms] — via le protocole DevTools (screenshot.mjs)
  [ -n "$CHROME" ] || { warn "pas de navigateur : $1 ignorée"; return 0; }
  CHROME="$(winpath "$CHROME")" timeout 90 node --experimental-websocket scripts/rapport/screenshot.mjs     "$2" "$OUT/$1" "${3:-1400}" "${4:-700}" "${5:-6000}" >/dev/null 2>&1     && ok "capture $OUT/$1" || warn "capture $1 impossible"
}
# panel <fichier.png> <id du panneau Grafana> [période]
panel() { shot "$1" "$GRAFANA/d-solo/$DASH/?orgId=1&panelId=$2&from=now-${3:-10m}&to=now&theme=light" 1200 450; }

# rec <fichier.txt> <titre> <commande...> : affiche et enregistre la commande et sa sortie
rec() {
  local file="$OUT/$1" title="$2"; shift 2
  { echo "# $title"; echo "# $(date '+%Y-%m-%d %H:%M:%S')"; echo "\$ $*"; echo; "$@" 2>&1; echo; } >> "$file"
  tail -n 25 "$file"
}

wait_http() { # wait_http <url> <code attendu> <secondes>
  for _ in $(seq "$3"); do
    [ "$(curl -s -o /dev/null -w '%{http_code}' "$1")" = "$2" ] && return 0; sleep 1
  done; return 1
}
json() { node -e "let s='';process.stdin.on('data',d=>s+=d).on('end',()=>{try{console.log(eval('JSON.parse(s)'+process.argv[1]))}catch(e){}})" "$1"; }

rm -f "$OUT"/[0-9][0-9]-*.txt   # garde les preuves du scénario tunisien (tn-*)

# ---------------------------------------------------------------- 0. démarrage
step "0. Démarrage de la stack"
if [ -z "${SKIP_UP:-}" ]; then
  "${COMPOSE[@]}" up -d --build || exit 1
else
  "${COMPOSE[@]}" up -d grafana >/dev/null   # applique l'accès anonyme en lecture seule
fi
wait_http "$GW/actuator/health" 200 300 && ok "Gateway prête" || { warn "Gateway injoignable"; exit 1; }
wait_http "$ASSET/actuator/health" 200 120 && ok "Asset Service prêt"
wait_http "$GRAFANA/api/health" 200 60 && ok "Grafana prêt"
rec 00-stack.txt "Conteneurs démarrés par docker compose up" docker compose ps --format "table {{.Name}}\t{{.Status}}"
sleep 20   # laisse Prometheus collecter quelques points (scrape toutes les 5 s)
[ -f "$OUT/00-grafana-etat-nominal.png" ] || panel 00-grafana-etat-nominal.png 1 5m   # garde la capture manuelle
shot 00-grafana-tableau.png "$GRAFANA/d/$DASH/?orgId=1&from=now-15m&to=now&kiosk&theme=light" 1600 1500
shot 00-swagger-gateway.png "$GW/swagger-ui.html" 1400 1000

# ---------------------------------------------------------------- 1. nominal
step "1. Déclarer une panne de bout en bout (REST → SOAP → gRPC)"
WHEN=$(node -e "console.log(new Date(Date.now()+86400000).toISOString())")
rec 01-panne-nominale.txt "REST via la Gateway : vérification de garantie (SOAP) puis création et planification (gRPC)" \
  curl -s -i -X POST "$GW/api/v1/equipments/1/maintenance-requests" -H "Content-Type: application/json" \
  -d "{\"description\":\"Écran qui clignote (rapport, cas nominal)\",\"scheduledAt\":\"$WHEN\"}"
INTER=$(curl -s -X POST "$GW/api/v1/equipments/1/maintenance-requests" -H "Content-Type: application/json" \
  -d "{\"description\":\"Clavier défaillant (rapport)\",\"scheduledAt\":\"$WHEN\"}" | json '.intervention.id')

# ---------------------------------------------------------------- 2. gRPC
step "2. Règle métier gRPC : transition interdite → FAILED_PRECONDITION → HTTP 409"
if [ -n "$INTER" ]; then
  rec 02-grpc-transition-refusee.txt "SCHEDULED → COMPLETED sans passer par IN_PROGRESS" \
    curl -s -i -X PATCH "$GW/api/v1/interventions/$INTER/status" -H "Content-Type: application/json" -d '{"status":"COMPLETED"}'
  rec 02-grpc-transition-refusee.txt "Transition autorisée SCHEDULED → IN_PROGRESS" \
    curl -s -i -X PATCH "$GW/api/v1/interventions/$INTER/status" -H "Content-Type: application/json" -d '{"status":"IN_PROGRESS"}'
else warn "intervention non créée : cas 2 ignoré"; fi
rec 02-grpc-intervention-inconnue.txt "Intervention inconnue → gRPC NOT_FOUND → HTTP 404" \
  curl -s -i "$GW/api/v1/interventions/00000000-0000-0000-0000-000000000000"

# ---------------------------------------------------------------- 3. SOAP
step "3. SOAP : WSDL et SOAP Fault métier"
rec 03-soap-fault.txt "GetWarrantyDetails sur un équipement sans garantie → SOAP Fault WARRANTY_NOT_FOUND" \
  curl -s -i -X POST "$GW/ws" -H "Content-Type: text/xml; charset=utf-8" --data-binary \
  '<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:w="http://assetpilot.com/warranty/v1"><soapenv:Body><w:GetWarrantyDetailsRequest><w:assetId>AST-999</w:assetId></w:GetWarrantyDetailsRequest></soapenv:Body></soapenv:Envelope>'
rec 03-soap-wsdl.txt "Contrat WSDL publié via la Gateway (extrait)" bash -c "curl -s '$GW/ws/warranties.wsdl' | head -n 30"

# ---------------------------------------------------------------- 4. panne Warranty
step "4. Panne du Warranty Service : retry, circuit breaker OPEN, repli UNKNOWN"
docker compose stop warranty-service >/dev/null && ok "warranty-service arrêté"
for i in 1 2 3 4 5 6; do
  curl -s -o /dev/null -X POST "$GW/api/v1/equipments/2/maintenance-requests" -H "Content-Type: application/json" \
    -d "{\"description\":\"Panne $i pendant l'arrêt du Warranty Service\"}"
done
rec 04-warranty-down.txt "Déclaration pendant la panne : la demande est créée, garantie en repli UNKNOWN" \
  curl -s -i -X POST "$GW/api/v1/equipments/2/maintenance-requests" -H "Content-Type: application/json" \
  -d '{"description":"Déclaration pendant la panne (rapport)"}'
rec 04-warranty-down.txt "État des circuit breakers (Actuator de l'Asset Service)" \
  bash -c "curl -s '$ASSET/actuator/circuitbreakers' | node -e \"let s='';process.stdin.on('data',d=>s+=d).on('end',()=>console.log(JSON.stringify(JSON.parse(s),null,2)))\""
sleep 25
panel 04-grafana-warranty-down.png 1 10m
panel 04-grafana-circuit-open.png 6 10m
panel 04-grafana-retries-repli.png 8 10m
docker compose start warranty-service >/dev/null && ok "warranty-service redémarré"
wait_http "http://localhost:8082/actuator/health" 200 120
sleep 40   # attente de HALF_OPEN puis CLOSED
for i in 1 2 3 4 5; do curl -s -o /dev/null "$GW/api/v1/equipments/2/warranty"; sleep 1; done
sleep 15
rec 04-warranty-retour.txt "Après redémarrage : la garantie est de nouveau vérifiée" curl -s -i "$GW/api/v1/equipments/2/warranty"
panel 04-grafana-circuit-retour.png 6 15m

# ---------------------------------------------------------------- 5. panne Asset (Gateway)
step "5. Panne de l'Asset Service : la Gateway répond 503 en Problem Details"
docker compose stop asset-service >/dev/null && ok "asset-service arrêté"
for i in $(seq 8); do curl -s -o /dev/null "$GW/api/v1/equipments"; done
rec 05-gateway-503.txt "GET /api/v1/equipments via la Gateway pendant la panne" curl -s -i "$GW/api/v1/equipments"
sleep 20
panel 05-grafana-asset-down.png 1 10m
panel 05-grafana-erreurs.png 4 10m
docker compose start asset-service >/dev/null && ok "asset-service redémarré"
wait_http "$ASSET/actuator/health" 200 180
rec 05-gateway-retour.txt "Après redémarrage" curl -s -o /dev/null -w "HTTP %{http_code}\n" "$GW/api/v1/equipments"

# ---------------------------------------------------------------- 6. RabbitMQ
step "6. Panne du Notification Service : les événements attendent dans RabbitMQ"
rec 06-rabbitmq-notifications.txt "Démonstration US-073 (scripts/demo-notifications.sh)" bash -c "COUNT=5 ./scripts/demo-notifications.sh 2>&1 | sed 's/\x1b\[[0-9;]*m//g'"
panel 06-grafana-rabbitmq-file.png 9 10m
panel 06-grafana-rabbitmq-debit.png 10 10m

# ---------------------------------------------------------------- 7. traçage, emails
step "7. Traçage distribué (Jaeger) et emails (MailHog)"
rec 07-alertes-garantie.txt "Déclenchement des alertes d'expiration de garantie" \
  curl -s -i -X POST "$GW/api/v1/equipments/warranty-expiring/alerts"
sleep 10
shot 07-jaeger-traces.png "http://localhost:16686/search?service=asset-service&limit=20&lookback=1h" 1500 900
TRACE=$(curl -s "http://localhost:16686/api/traces?service=asset-service&operation=http%20post%20%2Fapi%2Fv1%2Fequipments%2F%7Bid%7D%2Fmaintenance-requests&limit=1&lookback=1h" | json '.data[0].traceID')
[ -n "$TRACE" ] && shot 07-jaeger-trace-panne.png "http://localhost:16686/trace/$TRACE" 1500 900
shot 07-mailhog-emails.png "http://localhost:8025" 1400 800

step "Terminé"
ok "Preuves enregistrées dans $OUT/"
ls -1 "$OUT"
