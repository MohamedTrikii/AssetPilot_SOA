# Jeton Keycloak pour les scripts de démonstration (à sourcer).
#
# Si la Gateway exige une connexion (GET /auth/config → "enabled":true), chaque appel curl vers la
# Gateway reçoit « Authorization: Bearer <jeton> », obtenu par le compte AP_USER / AP_PASSWORD
# (par défaut un membre de l'équipe, rôle ADMIN) et renouvelé avant son expiration (15 min).
# Sécurité désactivée : rien ne change. Les autres URL (Grafana, Prometheus, Keycloak) ne reçoivent
# jamais le jeton.
#
#   source scripts/lib/auth.sh   puis   curl http://localhost:8083/api/v1/equipments

AP_GATEWAY="${AP_GATEWAY:-http://localhost:8083}"
AP_USER="${AP_USER:-mohamed.triki}"
AP_PASSWORD="${AP_PASSWORD:-mohamed}"
AP_CLIENT_ID="${AP_CLIENT_ID:-assetpilot-frontend}"
_AP_TOKEN=""
_AP_TOKEN_AT=0
_AP_SECURITY=""   # "", "on" ou "off" : lu une seule fois

_ap_security() {
  if [ -z "$_AP_SECURITY" ]; then
    if command curl -s --max-time 5 "$AP_GATEWAY/auth/config" | grep -q '"enabled":true'; then
      _AP_SECURITY=on
    else
      _AP_SECURITY=off
    fi
  fi
  [ "$_AP_SECURITY" = on ]
}

_ap_refresh_token() {
  local now; now=$(date +%s)
  if [ -z "$_AP_TOKEN" ] || [ $((now - _AP_TOKEN_AT)) -gt 600 ]; then
    local issuer
    issuer=$(command curl -s --max-time 5 "$AP_GATEWAY/auth/config" | sed -n 's/.*"issuer":"\([^"]*\)".*/\1/p')
    _AP_TOKEN=$(command curl -s --max-time 10 -d grant_type=password -d "client_id=$AP_CLIENT_ID" \
      -d "username=$AP_USER" -d "password=$AP_PASSWORD" "$issuer/protocol/openid-connect/token" \
      | sed -n 's/.*"access_token":"\([^"]*\)".*/\1/p')
    _AP_TOKEN_AT=$now
    [ -n "$_AP_TOKEN" ] || echo "⚠ Jeton Keycloak non obtenu pour $AP_USER : les appels recevront 401" >&2
  fi
}

# curl avec le jeton si l'un des arguments est une URL de la Gateway et que la sécurité est activée
ap_curl() {
  local arg
  for arg in "$@"; do
    case "$arg" in
      "$AP_GATEWAY"*)
        if _ap_security; then
          _ap_refresh_token
          command curl -H "Authorization: Bearer $_AP_TOKEN" "$@"
          return
        fi
        break ;;
    esac
  done
  command curl "$@"
}

curl() { ap_curl "$@"; }
