#!/usr/bin/env bash
# =============================================================================
# scenario-tunisie.sh — rapport final (US-034)
# Cas réel joué de bout en bout sur la stack Docker : le parc informatique d'une
# entreprise tunisienne (fictive), siège à Tunis (Lac 2) et agence à Sfax.
#
#   1. Le service IT reçoit un nouveau portable avec sa garantie fournisseur   REST + SOAP RegisterWarranty
#   2. Une comptable de l'agence de Sfax est enregistrée                       REST
#   3. Le portable lui est affecté                                             REST
#   4. Après une coupure d'électricité, l'écran reste noir : panne déclarée    REST → SOAP → gRPC
#   5. Le technicien prend l'intervention puis la termine                      REST → gRPC, RabbitMQ, emails
#   6. Le serveur du Warranty Service tombe pendant une autre déclaration      Resilience4j, Grafana
#
# Prérequis : stack démarrée (docker compose up -d), front-end sur http://localhost:5173 (npm run dev).
# Sorties : docs/rapport/captures/tn-*.txt et tn-*.png
# =============================================================================
set -uo pipefail
cd "$(dirname "$0")/../.."

OUT=docs/rapport/captures
GW="${GW:-http://localhost:8083}"
ASSET="${ASSET:-http://localhost:8081}"
FRONT="${FRONT:-http://localhost:5173}"
GRAFANA="${GRAFANA:-http://localhost:3001}"
mkdir -p "$OUT"; [ -n "${INCIDENT_EQ:-}" ] || rm -f "$OUT"/tn-*.txt

CYAN='\033[0;36m'; GREEN='\033[0;32m'; YELLOW='\033[1;33m'; NC='\033[0m'
step() { echo -e "\n${CYAN}━━━ $* ━━━${NC}"; }
ok()   { echo -e "${GREEN}✔ $*${NC}"; }
warn() { echo -e "${YELLOW}⚠ $*${NC}"; }

CHROME="${CHROME:-}"
for c in "/c/Program Files/Google/Chrome/Application/chrome.exe" \
         "/c/Program Files (x86)/Microsoft/Edge/Application/msedge.exe" \
         "$(command -v google-chrome 2>/dev/null)" "$(command -v chromium 2>/dev/null)"; do
  [ -z "$CHROME" ] && [ -n "$c" ] && [ -x "$c" ] && CHROME="$c"
done
# Jeton Keycloak ajouté aux appels de la Gateway quand la sécurité est activée
source scripts/lib/auth.sh

winpath() { command -v cygpath >/dev/null && cygpath -w "$1" || echo "$PWD/$1"; }
shot() { # <fichier.png> <url> [largeur] [hauteur] [attente ms] — via le protocole DevTools (screenshot.mjs)
  [ -n "$CHROME" ] || { warn "pas de navigateur : $1 ignorée"; return 0; }
  CHROME="$(winpath "$CHROME")" timeout 90 node --experimental-websocket scripts/rapport/screenshot.mjs     "$2" "$OUT/$1" "${3:-1500}" "${4:-850}" "${5:-6000}" >/dev/null 2>&1     && ok "capture $OUT/$1" || warn "capture $1 impossible"
}
panel() { shot "$1" "$GRAFANA/d-solo/assetpilot-overview/?orgId=1&panelId=$2&from=now-${3:-15m}&to=now&theme=light" 1200 450; }

# call <fichier> <titre> <méthode> <chemin> [corps JSON] : enregistre la requête et la réponse, garde le corps dans $BODY
call() {
  local file="$OUT/$1" title="$2" method="$3" path="$4" data="${5:-}" resp
  if [ -n "$data" ]; then
    # corps écrit en UTF-8 dans un fichier : passé en argument, Windows abîme les accents
    printf '%s' "$data" > "$OUT/.body.json"
    resp=$(curl -s -i -X "$method" "$GW$path" -H "Content-Type: application/json; charset=utf-8" --data-binary "@$OUT/.body.json")
    rm -f "$OUT/.body.json"
  else
    resp=$(curl -s -i -X "$method" "$GW$path")
  fi
  BODY=$(printf '%s' "$resp" | sed '1,/^\r\{0,1\}$/d')
  { echo "# $title"; echo "\$ curl -X $method $GW$path${data:+ -d '$data'}"; echo
    printf '%s\n' "$resp" | sed -n '1p'
    printf '%s' "$BODY" | node -e "let s='';process.stdin.on('data',d=>s+=d).on('end',()=>{try{console.log(JSON.stringify(JSON.parse(s),null,2))}catch(e){console.log(s)}})"
    echo; } >> "$file"
  echo "  $method $path → $(printf '%s' "$resp" | head -1 | tr -d '\r')"
}
field() { printf '%s' "$BODY" | node -e "let s='';process.stdin.on('data',d=>s+=d).on('end',()=>{try{const v=eval('JSON.parse(s)'+process.argv[1]);console.log(v??'')}catch(e){}})" "$1"; }

# Préchauffage : le premier appel gRPC après un démarrage peut dépasser la deadline de 3 s (JVM froide)
step "0. Préchauffage des services"
for _ in 1 2 3; do
  curl -s -o /dev/null "$GW/api/v1/equipments?size=1"
  curl -s -o /dev/null "$GW/api/v1/equipments/1/warranty"
  curl -s -o /dev/null "$GW/api/v1/interventions/00000000-0000-0000-0000-000000000000"
  curl -s -o /dev/null "$GW/api/v1/notifications?recipient=it-service&size=1"
  sleep 1
done
ok "services prêts"

TAG="AST-TN-$(date +%H%M)"            # étiquette unique pour pouvoir rejouer le scénario
TOMORROW=$(node -e "const d=new Date(Date.now()+86400000);d.setUTCHours(8,0,0,0);console.log(d.toISOString())")  # 09:00 heure de Tunis

# INCIDENT_EQ=<id> : rejoue seulement l'étape 6 sur un équipement déjà créé
if [ -n "${INCIDENT_EQ:-}" ]; then EQ=$INCIDENT_EQ; else

# ---------------------------------------------------------------------------
step "1. Tunis, service IT : réception d'un portable avec sa garantie fournisseur"
call tn-01-equipement.txt "Création de l'équipement ; l'Asset Service enregistre la garantie par SOAP (RegisterWarranty)" POST /api/v1/equipments \
  "{\"assetTag\":\"$TAG\",\"name\":\"Portable HP ProBook 450 G10 — agence de Sfax\",\"type\":\"LAPTOP\",\"brand\":\"HP\",\"model\":\"ProBook 450 G10\",\"serialNumber\":\"SN-HP-450-$TAG\",\"purchaseDate\":\"2026-09-15\",\"warranty\":{\"contractNumber\":\"GAR-TN-2026-0457-$TAG\",\"provider\":\"Distributeur informatique (Tunis)\",\"startDate\":\"2026-09-15\",\"endDate\":\"2028-09-14\"}}"
EQ=$(field '.id')
if [ -z "$EQ" ]; then   # premier appel juste après le démarrage : on réessaie une fois
  sleep 10; : > "$OUT/tn-01-equipement.txt"
  call tn-01-equipement.txt "Création de l'équipement ; l'Asset Service enregistre la garantie par SOAP (RegisterWarranty)" POST /api/v1/equipments \
    "{\"assetTag\":\"$TAG\",\"name\":\"Portable HP ProBook 450 G10 — agence de Sfax\",\"type\":\"LAPTOP\",\"brand\":\"HP\",\"model\":\"ProBook 450 G10\",\"serialNumber\":\"SN-HP-450-$TAG\",\"purchaseDate\":\"2026-09-15\",\"warranty\":{\"contractNumber\":\"GAR-TN-2026-0457-$TAG\",\"provider\":\"Distributeur informatique (Tunis)\",\"startDate\":\"2026-09-15\",\"endDate\":\"2028-09-14\"}}"
  EQ=$(field '.id')
fi
[ -n "$EQ" ] || { warn "équipement non créé : arrêt du scénario"; exit 1; }
ok "équipement $TAG créé (id $EQ)"
call tn-01-equipement.txt "Vérification de la garantie auprès du Warranty Service (SOAP CheckWarranty)" GET "/api/v1/equipments/$EQ/warranty"

# ---------------------------------------------------------------------------
step "2. Agence de Sfax : enregistrement d'une nouvelle comptable"
call tn-02-employee.txt "Création de l'employée" POST /api/v1/employees \
  "{\"firstName\":\"Rania\",\"lastName\":\"Trabelsi\",\"email\":\"rania.trabelsi.$TAG@assetpilot.tn\",\"department\":\"Comptabilité — agence de Sfax\",\"jobTitle\":\"Comptable\"}"
EMP=$(field '.id'); ok "employée créée (id $EMP)"

# ---------------------------------------------------------------------------
step "3. Affectation du portable à Rania Trabelsi"
call tn-03-affectation.txt "Affectation" POST /api/v1/assignments \
  "{\"equipmentId\":$EQ,\"employeeId\":$EMP,\"notes\":\"Poste de travail — agence de Sfax\"}"

# ---------------------------------------------------------------------------
step "4. Après une coupure d'électricité à Sfax, l'écran reste noir : déclaration de panne"
call tn-04-panne.txt "Déclaration : garantie vérifiée (SOAP) puis demande et intervention planifiée demain 09:00 (gRPC)" POST "/api/v1/equipments/$EQ/maintenance-requests" \
  "{\"description\":\"Écran noir au démarrage après une coupure d'électricité à l'agence de Sfax\",\"scheduledAt\":\"$TOMORROW\"}"
INTER=$(field '.intervention.id'); ok "intervention $INTER planifiée"
call tn-04-panne.txt "État de l'équipement après la déclaration" GET "/api/v1/equipments/$EQ"

# ---------------------------------------------------------------------------
step "5. Le technicien prend l'intervention, puis la termine"
call tn-05-intervention.txt "Tentative de clôture directe : refusée par le Maintenance Service (gRPC FAILED_PRECONDITION)" PATCH "/api/v1/interventions/$INTER/status" '{"status":"COMPLETED"}'
call tn-05-intervention.txt "Prise en charge par le technicien" PATCH "/api/v1/interventions/$INTER/status" '{"status":"IN_PROGRESS"}'
sleep 2
call tn-05-intervention.txt "Réparation terminée : l'équipement est libéré et un événement part dans RabbitMQ" PATCH "/api/v1/interventions/$INTER/status" '{"status":"COMPLETED"}'
call tn-05-intervention.txt "État de l'équipement après l'intervention" GET "/api/v1/equipments/$EQ"
sleep 5
call tn-05-intervention.txt "Notifications reçues par le service IT (Notification Service, via RabbitMQ)" GET "/api/v1/notifications?recipient=it-service&size=5"

shot tn-10-front-equipements.png "$FRONT/equipments" 1500 800
shot tn-11-front-equipement-detail.png "$FRONT/equipments/$EQ?tab=maintenance" 1500 950
shot tn-12-front-employee.png "$FRONT/employees/$EMP" 1500 850
shot tn-13-front-intervention.png "$FRONT/interventions/$INTER" 1500 950
fi

# ---------------------------------------------------------------------------
step "6. Incident : le serveur du Warranty Service tombe pendant une nouvelle déclaration"
docker compose stop warranty-service >/dev/null && ok "warranty-service arrêté (panne serveur simulée)"
: > "$OUT/tn-06-incident.txt"
{ echo "# Premières déclarations pendant la panne (le circuit 'warranty' compte les échecs)"; echo; } >> "$OUT/tn-06-incident.txt"
for i in 1 2 3 4 5 6; do
  printf '{"description":"Clavier qui ne répond plus (essai %s pendant la panne)"}' "$i" > "$OUT/.body.json"
  curl -s -o /dev/null -w "essai $i : HTTP %{http_code} en %{time_total} s\n" -X POST "$GW/api/v1/equipments/$EQ/maintenance-requests" \
    -H "Content-Type: application/json; charset=utf-8" --data-binary "@$OUT/.body.json" | tee -a "$OUT/tn-06-incident.txt"
done
rm -f "$OUT/.body.json"; echo >> "$OUT/tn-06-incident.txt"
call tn-06-incident.txt "Déclaration pendant la panne : acceptée, garantie en repli UNKNOWN" POST "/api/v1/equipments/$EQ/maintenance-requests" \
  '{"description":"Clavier qui ne répond plus — agence de Sfax"}'
{ echo "# Circuit breakers de l'Asset Service pendant la panne"; echo "\$ curl $ASSET/actuator/circuitbreakers"; echo
  curl -s "$ASSET/actuator/circuitbreakers" | node -e "let s='';process.stdin.on('data',d=>s+=d).on('end',()=>console.log(JSON.stringify(JSON.parse(s),null,2)))"; } >> "$OUT/tn-06-incident.txt"
sleep 25
panel tn-20-grafana-panne-etat.png 1
panel tn-21-grafana-panne-circuit.png 6
panel tn-22-grafana-panne-repli.png 8
docker compose start warranty-service >/dev/null && ok "warranty-service redémarré"
for _ in $(seq 120); do [ "$(curl -s -o /dev/null -w '%{http_code}' http://localhost:8082/actuator/health)" = 200 ] && break; sleep 1; done
sleep 35
for _ in 1 2 3 4 5; do curl -s -o /dev/null "$GW/api/v1/equipments/$EQ/warranty"; sleep 1; done
sleep 15
call tn-06-incident.txt "Après le redémarrage : la garantie est de nouveau vérifiée" GET "/api/v1/equipments/$EQ/warranty"
panel tn-23-grafana-retour.png 6 20m

# ---------------------------------------------------------------------------
step "7. Traçage et emails"
sleep 5
TRACE=$(curl -s "http://localhost:16686/api/traces?service=asset-service&operation=http%20post%20%2Fapi%2Fv1%2Fequipments%2F%7Bid%7D%2Fmaintenance-requests&limit=20&lookback=1h" | node -e "
let s='';process.stdin.on('data',d=>s+=d).on('end',()=>{try{const t=JSON.parse(s).data
 .filter(t=>t.spans.some(x=>/maintenance-requests/.test(x.operationName)))
 .sort((a,b)=>Object.keys(b.processes).length-Object.keys(a.processes).length||b.spans.length-a.spans.length);console.log(t[0]?t[0].traceID:'')}catch(e){}})")
[ -n "$TRACE" ] && shot tn-30-jaeger-trace.png "http://localhost:16686/trace/$TRACE" 1500 900 || warn "aucune trace trouvée"
shot tn-31-mailhog.png "http://localhost:8025" 1400 800
shot tn-32-grafana-tableau.png "$GRAFANA/d/assetpilot-overview/?orgId=1&from=now-20m&to=now&kiosk&theme=light" 1600 1500

step "Terminé"
[ -n "${INCIDENT_EQ:-}" ] || echo "Équipement $TAG (id $EQ) · employée ${EMP:-} · intervention ${INTER:-} · trace ${TRACE:-—}" | tee "$OUT/tn-00-resume.txt"
ls -1 "$OUT"/tn-*
