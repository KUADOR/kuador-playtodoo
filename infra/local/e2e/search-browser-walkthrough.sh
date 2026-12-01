#!/usr/bin/env bash
# Browser walkthrough of the search epic (epic PLATODO-97, task PLATODO-149): `app` on the subdomain of a new complex
# and the `backoffice` without the mock, against the real api through the local proxy. Prepares a SUPER_ADMIN and a
# complex with its owner, then runs search-browser-walkthrough.cjs, which prints a Markdown table and saves the
# screenshots.
#
# Requirements: the local environment running (infra/local/README.md) with `app` (`pnpm dev`) and the backoffice
# without the mock (`npm run start:api`); curl, jq, openssl, htpasswd, node and the playwright package with Chromium.
#
# Local development only. It writes straight to the local PostgreSQL what no endpoint creates yet: the SUPER_ADMIN, the
# owner password (random, kept in memory, stored only as a BCrypt hash) and test values for the plan currencies and
# periodicities when they are still empty.
#
# Usage:  CAPTURE_DIR=<folder> PLAYWRIGHT_NODE_PATH=<node_modules with playwright> \
#           infra/local/e2e/search-browser-walkthrough.sh [> walkthrough.md]
#   PROXY_PORT        port of the local proxy (default 8000)
#   COMPOSE_PROJECT   docker compose project of infra/local (default platodo-local)
#   PLATODO_PSQL      psql command of a PostgreSQL outside Docker (see search-walkthrough.sh)
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
readonly SCRIPT_DIR
readonly COMPOSE_FILE="$SCRIPT_DIR/../compose.yaml"
readonly COMPOSE_PROJECT="${COMPOSE_PROJECT:-platodo-local}"
readonly PORT="${PROXY_PORT:-8000}"
readonly GLOBAL_API="http://api.localhost:$PORT/api/v1"
readonly TEST_CURRENCY="USD"
readonly TEST_PERIODICITY="MONTHLY"
: "${CAPTURE_DIR:?Set CAPTURE_DIR to the folder for the screenshots}"
: "${PLAYWRIGHT_NODE_PATH:?Set PLAYWRIGHT_NODE_PATH to a node_modules folder that has playwright}"
RUN_ID="$(date +%s)"
readonly RUN_ID
readonly SUBDOMAIN="perfil$RUN_ID"

PASSWORD="$(openssl rand -base64 24)"
readonly PASSWORD
PASSWORD_HASH="{bcrypt}$(printf '%s' "$PASSWORD" | htpasswd -niBC 10 "" | tr -d ':\n')"
readonly PASSWORD_HASH
WORK_DIR="$(mktemp -d "${TMPDIR:-/tmp}/platodo-search-browser-e2e.XXXXXX")"
readonly WORK_DIR
trap 'rm -rf "$WORK_DIR"' EXIT

sql() {
  if [[ -n "${PLATODO_PSQL:-}" ]]; then
    # shellcheck disable=SC2086 # PLATODO_PSQL is a command line on purpose.
    $PLATODO_PSQL -v ON_ERROR_STOP=1 -qtA -c "$1"
  else
    docker compose -p "$COMPOSE_PROJECT" -f "$COMPOSE_FILE" exec -T postgres \
      psql -U platodo -d platodo -v ON_ERROR_STOP=1 -qtA -c "$1"
  fi
}

api() { # api METHOD PATH [JSON] → body; fails on any non-2xx answer
  local args=(-sf -X "$1" "$GLOBAL_API/platform$2" -H "Authorization: Bearer $token")
  [[ -n "${3:-}" ]] && args+=(-H 'Content-Type: application/json' --data-binary @-)
  printf '%s' "${3:-}" | curl "${args[@]}"
}

admin_email="e2e-search-admin-$RUN_ID@example.test"
owner_email="owner-$SUBDOMAIN@example.test"
sql "INSERT INTO global.platform_user (id, email, password_hash, role, status, created_at, display_name)
     VALUES (gen_random_uuid(), '$admin_email', '$PASSWORD_HASH', 'SUPER_ADMIN', 'ACTIVE', now(), 'E2E Búsqueda')" >/dev/null
sql "UPDATE global.platform_parameter SET value = '[\"$TEST_CURRENCY\"]'::jsonb WHERE key = 'plan.currencies' AND value = '[]'::jsonb" >/dev/null
sql "UPDATE global.platform_parameter SET value = '[\"$TEST_PERIODICITY\"]'::jsonb WHERE key = 'plan.periodicities' AND value = '[]'::jsonb" >/dev/null
token="$(jq -nc --arg e "$admin_email" --arg p "$PASSWORD" '{email: $e, password: $p}' \
  | curl -sf -X POST "$GLOBAL_API/auth/platform/login" -H 'Content-Type: application/json' --data-binary @- | jq -r .accessToken)"
plan_id="$(api POST /plans "$(jq -nc --arg n "Plan perfil E2E $RUN_ID" --arg c "$TEST_CURRENCY" --arg p "$TEST_PERIODICITY" \
  '{name: $n, price: "100.00", currency: $c, periodicity: $p, courtLimit: 4, userLimit: 10}')" | jq -r .id)"
api POST "/plans/$plan_id/publication" >/dev/null
complex_id="$(api POST /complexes "$(jq -nc --arg s "$SUBDOMAIN" --arg o "$owner_email" --arg p "$plan_id" \
  '{displayName: "Canchas del recorrido", subdomain: $s, ownerEmail: $o, planId: $p}')" | jq -r .id)"
schema="$(sql "SELECT schema_name FROM global.tenant WHERE id = '$complex_id'")"
sql "UPDATE $schema.staff_user SET password_hash = '$PASSWORD_HASH' WHERE email = '$owner_email'" >/dev/null

# A valid PNG of 1 × 1 pixel for the first photo.
printf '%s' 'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==' \
  | openssl base64 -d -A >"$WORK_DIR/portada.png"

echo "# Recorrido en el navegador · perfil público y ubicaciones (corrida $RUN_ID)"
echo
echo "\`app\` en \`http://$SUBDOMAIN.localhost:$PORT\` y backoffice sin mock en \`http://admin.localhost:$PORT\`. $(date -u +%Y-%m-%dT%H:%M:%SZ)."
echo
status=0
APP_URL="http://$SUBDOMAIN.localhost:$PORT" OWNER_EMAIL="$owner_email" BACKOFFICE_URL="http://admin.localhost:$PORT" \
  ADMIN_EMAIL="$admin_email" LOGIN_PASSWORD="$PASSWORD" PHOTO_FILE="$WORK_DIR/portada.png" CAPTURE_DIR="$CAPTURE_DIR" \
  NODE_PATH="$PLAYWRIGHT_NODE_PATH" node "$SCRIPT_DIR/search-browser-walkthrough.cjs" || status=$?

echo
# The owner saved the point the map showed: the player searches from that same point.
point="$(curl -s "http://$SUBDOMAIN.localhost:$PORT/api/v1/public/complex" | jq -r '"lat=\(.latitude)&lon=\(.longitude)"')"
visible="$(curl -s "$GLOBAL_API/public/complexes/nearby?$point&size=50" \
  | jq --arg s "$SUBDOMAIN" '[.complexes[] | select(.subdomain == $s)] | length')"
echo "Después del recorrido, \`$SUBDOMAIN\` aparece en «Cerca de ti» desde su punto: $([[ "$visible" == 1 ]] && echo sí || echo no)."
[[ "$visible" == 1 ]] || status=1
exit "$status"
