#!/usr/bin/env bash
# End-to-end walkthrough of the search of complexes (epic PLATODO-97, task PLATODO-149).
#
# Runs against the real api through the subdomain proxy (infra/local), never against a mock, and walks the acceptance
# criteria of «Diseño de la solución» v5 that the api answers (CA1 to CA20): nearby search and its radius, search by
# zone and its suggestions, public profile and photos of the owner, sync of the global catalog, public detail and
# availability without a session, isolation between complexes and the location catalog of the backoffice. Prints a
# Markdown table (one row per step, tagged with its criteria) and exits non-zero if any step fails.
#
# Requirements: the local environment running (infra/local/README.md); curl, jq, openssl and htpasswd.
#
# Local development only. It writes straight to the local PostgreSQL what no endpoint creates yet: a SUPER_ADMIN, an
# OPERATOR and the staff passwords (random, kept in memory, stored only as BCrypt hashes), and test values for the plan
# currencies and periodicities when they are still empty. Every complex of a run is placed around its own point, so
# runs on the same database do not see each other.
#
# Usage:  infra/local/e2e/search-walkthrough.sh [> walkthrough.md]
#   PROXY_PORT        port of the local proxy (default 8000)
#   COMPOSE_PROJECT   docker compose project of infra/local (default platodo-local)
#   PLATODO_PSQL      psql command of a PostgreSQL outside Docker, for example
#                     "psql -h 127.0.0.1 -p 5433 -U platodo -d platodo" (default: psql inside the compose service)
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
readonly SCRIPT_DIR
readonly COMPOSE_FILE="$SCRIPT_DIR/../compose.yaml"
readonly COMPOSE_PROJECT="${COMPOSE_PROJECT:-platodo-local}"
readonly ROOT_DOMAIN="localhost"
readonly PORT="${PROXY_PORT:-8000}"
readonly GLOBAL_API="http://api.$ROOT_DOMAIN:$PORT/api/v1"
readonly PLATFORM="$GLOBAL_API/platform"
readonly TEST_CURRENCY="USD"
readonly TEST_PERIODICITY="MONTHLY"
# Degrees of latitude in one kilometre (the Earth's mean radius, as the search uses).
readonly KM_IN_DEGREES="0.0089932"
readonly SYNC_WAIT_SECS=5
readonly OVERSIZED_PHOTO_BYTES=$((6 * 1024 * 1024))
RUN_ID="$(date +%s)"
readonly RUN_ID
readonly PREFIX="busq$RUN_ID"

PASSWORD="$(openssl rand -base64 24)"
readonly PASSWORD
PASSWORD_HASH="{bcrypt}$(printf '%s' "$PASSWORD" | htpasswd -niBC 10 "" | tr -d ':\n')"
readonly PASSWORD_HASH
WORK_DIR="$(mktemp -d "${TMPDIR:-/tmp}/platodo-search-e2e.XXXXXX")"
readonly WORK_DIR
trap 'rm -rf "$WORK_DIR"' EXIT

# The point of the player of this run: a cell of a grid over Ecuador, 0.25° × 0.3° apart (more than 2 × 15 km), so
# runs that follow each other on the same database never see each other's complexes.
PLAYER_LAT="$(awk -v r="$RUN_ID" 'BEGIN { printf "%.6f", -4 + (r % 20) * 0.25 }')"
readonly PLAYER_LAT
PLAYER_LON="$(awk -v r="$RUN_ID" 'BEGIN { printf "%.6f", -80 + (int(r / 20) % 15) * 0.3 }')"
readonly PLAYER_LON

failures=0
step=0
# Set by request(): status code, body and headers of the last answer.
status=""
body=""

tenant_api() { echo "http://$1.$ROOT_DOMAIN:$PORT/api/v1"; }

sql() {
  if [[ -n "${PLATODO_PSQL:-}" ]]; then
    # shellcheck disable=SC2086 # PLATODO_PSQL is a command line on purpose.
    $PLATODO_PSQL -v ON_ERROR_STOP=1 -qtA -c "$1"
  else
    docker compose -p "$COMPOSE_PROJECT" -f "$COMPOSE_FILE" exec -T postgres \
      psql -U platodo -d platodo -v ON_ERROR_STOP=1 -qtA -c "$1"
  fi
}

# request METHOD URL [TOKEN] [JSON]: the JSON body goes through stdin so it never shows up in `ps`.
request() {
  local method="$1" url="$2" token="${3:-}" json="${4:-}"
  local args=(-s -o "$WORK_DIR/body" -D "$WORK_DIR/headers" -w '%{http_code}' -X "$method" "$url"
    -H 'Accept: application/json, application/problem+json')
  [[ -n "$token" ]] && args+=(-H "Authorization: Bearer $token")
  [[ -n "$json" ]] && args+=(-H 'Content-Type: application/json' --data-binary @-)
  status="$(printf '%s' "$json" | curl "${args[@]}")"
  body="$(cat "$WORK_DIR/body")"
}

# upload TOKEN SUBDOMAIN FILE NAME: multipart upload of a photo of the public profile.
upload() {
  status="$(curl -s -o "$WORK_DIR/body" -w '%{http_code}' -X POST "$(tenant_api "$2")/public-profile/photos" \
    -H 'Accept: application/json, application/problem+json' -H "Authorization: Bearer $1" \
    -F "file=@$3;filename=$4")"
  body="$(cat "$WORK_DIR/body")"
}

header() { grep -i "^$1:" "$WORK_DIR/headers" | head -1 | cut -d' ' -f2- | tr -d '\r'; }

field() { jq -r "$1 // empty" <<<"$body" 2>/dev/null || true; }

# check CRITERIA DESCRIPTION REQUEST EXPECTED OBTAINED
check() {
  local criteria="$1" description="$2" sent="$3" expected="$4" obtained="$5" result="OK"
  step=$((step + 1))
  if [[ "$expected" != "$obtained" ]]; then
    result="FALLA"
    failures=$((failures + 1))
  fi
  echo "| $step | $criteria | $description | \`$sent\` | $expected | $obtained | $result |"
}

seed_platform_user() { # seed_platform_user EMAIL ROLE NAME
  sql "INSERT INTO global.platform_user (id, email, password_hash, role, status, created_at, display_name)
       VALUES (gen_random_uuid(), '$1', '$PASSWORD_HASH', '$2', 'ACTIVE', now(), '$3')" >/dev/null
}

seed_empty_plan_option() { # seed_empty_plan_option KEY VALUE: test value only while the parameter is still empty
  sql "UPDATE global.platform_parameter SET value = '[\"$2\"]'::jsonb WHERE key = '$1' AND value = '[]'::jsonb" >/dev/null
}

set_location_capability() { # set_location_capability true|false
  request GET "$PLATFORM/operator-capabilities" "$super_token"
  request PUT "$PLATFORM/operator-capabilities" "$super_token" \
    "$(jq -nc --argjson v "$(field .version)" --argjson e "$1" '{version: $v, changes: [{key: "LOCATION_CATALOG_MANAGE", enabled: $e}]}')"
}

login() { # login URL EMAIL → token
  request POST "$1" "" "$(jq -nc --arg email "$2" --arg password "$PASSWORD" '{email: $email, password: $password}')"
  field .accessToken
}

register_complex() { # register_complex NAME SUBDOMAIN → complex id; the owner gets the run password
  local owner="owner-$2@example.test"
  request POST "$PLATFORM/complexes" "$super_token" \
    "$(jq -nc --arg n "$1" --arg s "$2" --arg o "$owner" --arg p "$plan_id" '{displayName: $n, subdomain: $s, ownerEmail: $o, planId: $p}')"
  local id
  id="$(field .id)"
  sql "UPDATE $(sql "SELECT schema_name FROM global.tenant WHERE id = '$id'").staff_user
       SET password_hash = '$PASSWORD_HASH' WHERE email = '$owner'" >/dev/null
  echo "$id"
}

owner_token() { login "$(tenant_api "$1")/auth/staff/login" "owner-$1@example.test"; }

latitude_at() { awk -v lat="$PLAYER_LAT" -v km="$1" -v d="$KM_IN_DEGREES" 'BEGIN { printf "%.6f", lat + km * d }'; }

save_profile() { # save_profile TOKEN SUBDOMAIN NAME KM_NORTH CITY_ID ZONE_ID
  request PUT "$(tenant_api "$2")/public-profile" "$1" \
    "$(jq -nc --arg n "$3" --arg a "Dirección de prueba $3" --argjson lat "$(latitude_at "$4")" --argjson lon "$PLAYER_LON" \
      --arg c "$5" --arg z "$6" \
      '{name: $n, address: $a, neighborhood: null, latitude: $lat, longitude: $lon, cityId: $c, zoneId: $z}')"
}

nearby() { request GET "$GLOBAL_API/public/complexes/nearby?lat=$PLAYER_LAT&lon=$PLAYER_LON&size=50"; }

# Subdomains of this run in the last answer, in its order.
run_subdomains() { jq -r --arg p "$PREFIX" '[.complexes[].subdomain | select(startswith($p))] | join(" ")' <<<"$body"; }

catalog_row() { # catalog_row TENANT_ID COLUMNS
  sql "SELECT $2 FROM global.complex_catalog WHERE tenant_id = '$1'"
}

wait_for_catalog() { # wait_for_catalog TENANT_ID COLUMN EXPECTED: the catalog applies a change after the commit
  local waited=0
  until [[ "$(catalog_row "$1" "$2")" == "$3" ]] || ((waited >= SYNC_WAIT_SECS)); do
    sleep 1
    waited=$((waited + 1))
  done
  catalog_row "$1" "$2"
}

# A valid PNG of 1 × 1 pixel, a text file named .jpg and a file over 5 MB with a PNG signature.
printf '%s' 'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==' \
  | openssl base64 -d -A >"$WORK_DIR/photo.png"
printf 'not an image\n' >"$WORK_DIR/not-an-image.jpg"
{ head -c 8 "$WORK_DIR/photo.png"; head -c "$OVERSIZED_PHOTO_BYTES" /dev/zero; } >"$WORK_DIR/oversized.png"

echo "# Recorrido de extremo a extremo · búsqueda de canchas cercanas (corrida $RUN_ID)"
echo
echo "Entorno local por subdominios (\`*.$ROOT_DOMAIN:$PORT\`), api real, sin mock. $(date -u +%Y-%m-%dT%H:%M:%SZ)."
echo "Punto del jugador: $PLAYER_LAT, $PLAYER_LON. Complejos de la corrida: \`$PREFIX*\`."
echo
echo "| # | CA | Paso | Solicitud | Esperado | Obtenido | Resultado |"
echo "|---|---|---|---|---|---|---|"

# --- Preparación: equipo Kuador, plan y catálogo real de ubicaciones ------------------------------------------------
super_email="e2e-super-$RUN_ID@example.test"
operator_email="e2e-operator-$RUN_ID@example.test"
seed_platform_user "$super_email" SUPER_ADMIN "E2E Super $RUN_ID"
seed_platform_user "$operator_email" OPERATOR "E2E Operador $RUN_ID"
seed_empty_plan_option plan.currencies "$TEST_CURRENCY"
seed_empty_plan_option plan.periodicities "$TEST_PERIODICITY"
super_token="$(login "$GLOBAL_API/auth/platform/login" "$super_email")"
operator_token="$(login "$GLOBAL_API/auth/platform/login" "$operator_email")"
request POST "$PLATFORM/plans" "$super_token" \
  "$(jq -nc --arg n "Plan búsqueda $RUN_ID" --arg c "$TEST_CURRENCY" --arg p "$TEST_PERIODICITY" \
    '{name: $n, price: "100.00", currency: $c, periodicity: $p, courtLimit: 4, userLimit: 10}')"
plan_id="$(field .id)"
request POST "$PLATFORM/plans/$plan_id/publication" "$super_token"
check "—" "Plan publicado para dar de alta los complejos" "POST api/platform/plans/{id}/publication" "200 PUBLISHED" "$status $(field .status)"

request GET "$GLOBAL_API/public/locations/cities"
quito_id="$(jq -r '.[] | select(.name == "Quito") | .id' <<<"$body")"
check "11" "Catálogo real del INEC cargado: ciudades activas y Quito" "GET api/public/locations/cities" "200 223 1" \
  "$status $(jq 'length' <<<"$body") $(jq '[.[] | select(.name == "Quito")] | length' <<<"$body")"
request GET "$GLOBAL_API/public/locations/cities/$quito_id/zones"
inaquito_id="$(jq -r '.[] | select(.name == "Iñaquito") | .id' <<<"$body")"
check "11" "Zonas de Quito con parroquias urbanas y rurales" "GET api/public/locations/cities/{Quito}/zones" "200 Iñaquito RURAL+URBAN" \
  "$status $(jq -r '.[] | select(.name == "Iñaquito") | .name' <<<"$body") $(jq -r '[.[].type] | unique | join("+")' <<<"$body")"

# --- CA19, CA20: catálogo de ubicaciones desde el backoffice ---------------------------------------------------------
# The capability is shared by every OPERATOR: an earlier run may have left it on.
set_location_capability false
zone_name="Zona E2E $RUN_ID"
request POST "$GLOBAL_API/locations/zones" "$operator_token" "$(jq -nc --arg c "$quito_id" --arg n "$zone_name" '{cityId: $c, name: $n, type: "URBAN"}')"
check "19" "Un OPERATOR sin la función no cambia el catálogo" "POST api/locations/zones" "403" "$status"
set_location_capability true
check "19" "El SUPER_ADMIN da la función «catálogo de ubicaciones»" "PUT api/platform/operator-capabilities" "200" "$status"
request POST "$GLOBAL_API/locations/zones" "$operator_token" "$(jq -nc --arg c "$quito_id" --arg n "$zone_name" '{cityId: $c, name: $n, type: "URBAN"}')"
check "19" "Con la función, el OPERATOR agrega una zona" "POST api/locations/zones" "201 $zone_name true" "$status $(field .name) $(field .active)"
new_zone_id="$(field .id)"
request GET "$GLOBAL_API/public/locations/cities/$quito_id/zones"
check "19" "La lista de app la muestra de inmediato" "GET api/public/locations/cities/{Quito}/zones" "1" \
  "$(jq --arg id "$new_zone_id" '[.[] | select(.id == $id)] | length' <<<"$body")"
renamed_zone="Zona E2E renombrada $RUN_ID"
request PUT "$GLOBAL_API/locations/zones/$new_zone_id" "$operator_token" "$(jq -nc --arg n "$renamed_zone" '{name: $n, active: true}')"
request GET "$GLOBAL_API/public/locations/cities/$quito_id/zones"
check "19" "Un renombre se ve de inmediato" "PUT api/locations/zones/{id} → GET .../zones" "$renamed_zone" \
  "$(jq -r --arg id "$new_zone_id" '.[] | select(.id == $id) | .name' <<<"$body")"
request DELETE "$GLOBAL_API/locations/zones/$new_zone_id" "$super_token"
deleted_status="$status"
request GET "$GLOBAL_API/public/locations/cities/$quito_id/zones"
check "20" "No hay borrado: la zona sigue en el catálogo" "DELETE api/locations/zones/{id}" "no 2xx · 1" \
  "$([[ "$deleted_status" == 2* ]] && echo "$deleted_status" || echo "no 2xx") · $(jq --arg id "$new_zone_id" '[.[] | select(.id == $id)] | length' <<<"$body")"

# --- Alta de complejos y perfil público (CA8 a CA11) ----------------------------------------------------------------
# A, B y C a 1, 3 y 2 km en Iñaquito; E a 12 km en la zona nueva; F a 20 km; D sin foto (incompleto).
# Bash 3 (macOS) has no associative arrays: the id and token of complex X live in id_X and token_X.
id_of() { local name="id_$1"; echo "${!name}"; }
token_of() { local name="token_$1"; echo "${!name}"; }
name_of() { echo "Complejo $(tr '[:lower:]' '[:upper:]' <<<"$1") $RUN_ID"; }
km_of() { case "$1" in a) echo 1 ;; b) echo 3 ;; c) echo 2 ;; d) echo 1.5 ;; e) echo 12 ;; f) echo 20 ;; esac; }
zone_of() { if [[ "$1" == e ]]; then echo "$new_zone_id"; else echo "$inaquito_id"; fi; }
signed_in=0
for key in a b c d e f; do
  printf -v "id_$key" '%s' "$(register_complex "$(name_of "$key")" "$PREFIX$key")"
  printf -v "token_$key" '%s' "$(owner_token "$PREFIX$key")"
  [[ -n "$(token_of "$key")" ]] && signed_in=$((signed_in + 1))
done
check "—" "Alta de 6 complejos; cada propietario inicia sesión en su subdominio" "POST api/platform/complexes ×6" "6" "$signed_in"

request GET "$(tenant_api "${PREFIX}a")/public-profile" "$token_a"
check "9" "Un perfil nuevo dice qué le falta" "GET a/public-profile" "200 false ADDRESS,LOCATION_POINT,PHOTO,ZONE" \
  "$status $(field '.complete | tostring') $(jq -r '.missing | sort | join(",")' <<<"$body")"

for key in a b c d e f; do
  save_profile "$(token_of "$key")" "$PREFIX$key" "$(name_of "$key")" "$(km_of "$key")" "$quito_id" "$(zone_of "$key")"
  [[ "$key" == d ]] || upload "$(token_of "$key")" "$PREFIX$key" "$WORK_DIR/photo.png" portada.png
done
check "8" "El propietario guarda punto, ciudad y zona" "PUT a/public-profile" "200 Iñaquito Quito" \
  "$(save_profile "$token_a" "${PREFIX}a" "Complejo A $RUN_ID" 1 "$quito_id" "$inaquito_id"; echo "$status $(field .zone.name) $(field .city.name)")"
check "8" "El catálogo guarda latitud, longitud, ciudad y zona" "SQL global.complex_catalog" \
  "$(latitude_at 1)|$PLAYER_LON|$quito_id|$inaquito_id" \
  "$(wait_for_catalog "$id_a" "latitude::text || '|' || longitude::text || '|' || city_id || '|' || zone_id" \
    "$(latitude_at 1)|$PLAYER_LON|$quito_id|$inaquito_id")"
check "9" "Sin foto el complejo no es visible" "SQL complex_catalog.visible de D" "false" "$(catalog_row "$id_d" "visible::text")"
request GET "$(tenant_api "${PREFIX}d")/public-profile" "$token_d"
check "9" "app indica qué falta" "GET d/public-profile" "200 PHOTO" "$status $(jq -r '.missing | join(",")' <<<"$body")"

for photo in 2 3 4 5; do upload "$token_a" "${PREFIX}a" "$WORK_DIR/photo.png" "foto-$photo.png"; done
check "10" "Quinta foto aceptada" "POST a/public-profile/photos" "201" "$status"
upload "$token_a" "${PREFIX}a" "$WORK_DIR/photo.png" foto-6.png
check "10" "La sexta foto se rechaza" "POST a/public-profile/photos" "422 PHOTO_LIMIT_REACHED" "$status $(field .code)"
request GET "$(tenant_api "${PREFIX}b")/public-profile/photos" "$token_b"
only_photo_b="$(field '.photos[0].id')"
request DELETE "$(tenant_api "${PREFIX}b")/public-profile/photos/$only_photo_b" "$token_b"
check "10" "La única foto no se quita" "DELETE b/public-profile/photos/{id}" "422 PHOTO_MINIMUM_REQUIRED" "$status $(field .code)"
upload "$token_c" "${PREFIX}c" "$WORK_DIR/not-an-image.jpg" no-es-imagen.jpg
check "11" "Un archivo que no es imagen por su firma se rechaza" "POST c/public-profile/photos" "422 PHOTO_TYPE_NOT_ALLOWED" "$status $(field .code)"
upload "$token_c" "${PREFIX}c" "$WORK_DIR/oversized.png" grande.png
check "11" "Una foto de más de 5 MB se rechaza" "POST c/public-profile/photos" "413 PHOTO_TOO_LARGE" "$status $(field .code)"
request GET "$(tenant_api "${PREFIX}c")/public-profile/photos" "$token_c"
check "11" "Lo rechazado no se guarda" "GET c/public-profile/photos" "1" "$(jq '.photos | length' <<<"$body")"

# --- CA1, CA2, CA6, CA7: cercanos ------------------------------------------------------------------------------------
for key in a b c e f; do wait_for_catalog "$(id_of "$key")" "visible::text" true >/dev/null; done
nearby
check "1, 2" "Cercanos por distancia; menos de 10 a 10 km amplía a 15 km" "GET api/public/complexes/nearby" \
  "200 15 true ${PREFIX}a ${PREFIX}c ${PREFIX}b ${PREFIX}e" \
  "$status $(field .radiusKm) $(field '.radiusExpanded | tostring') $(run_subdomains)"
check "2" "Ningún resultado pasa de 15 km" "GET api/public/complexes/nearby" "true" \
  "$(jq '[.complexes[].distanceKm] | all(. <= 15)' <<<"$body")"
card="$(jq -c --arg s "${PREFIX}a" '.complexes[] | select(.subdomain == $s)' <<<"$body")"
check "6" "Tarjeta: nombre, dirección, foto de portada y distancia" "GET api/public/complexes/nearby" \
  "Complejo A $RUN_ID|Dirección de prueba Complejo A $RUN_ID|Iñaquito|1|portada" \
  "$(jq -r '"\(.name)|\(.address)|\(.zoneName)|\(.distanceKm | round)|\(if (.coverPhotoUrl | test("/public/complex/photos/")) then "portada" else .coverPhotoUrl end)"' <<<"$card")"
check "6, 7" "Sin canchas registradas no hay precio (épica de alta de canchas pendiente)" "GET api/public/complexes/nearby" \
  "null null USD" "$(jq -r '"\(.minPricePerHourCents) \(.maxPricePerHourCents) \(.currency)"' <<<"$card")"
cover_url="$(jq -r '.coverPhotoUrl' <<<"$card")"
photo_status="$(curl -s -o /dev/null -w '%{http_code} %{content_type}' "$cover_url")"
check "6" "La foto de portada se sirve en el host del complejo" "GET a/public/complex/photos/{id}" "200 image/png" "$photo_status"

# --- CA4, CA5: búsqueda por zona y sugerencias ------------------------------------------------------------------------
request GET "$GLOBAL_API/public/locations/zones/suggestions?text=i%C3%B1aqu"
check "4" "Sugerencias de zonas del catálogo de Ecuador" "GET api/public/locations/zones/suggestions?text=iñaqu" \
  "200 Iñaquito, Quito" "$status $(jq -r '[.suggestions[].label] | map(select(. == "Iñaquito, Quito")) | first // "sin sugerencia"' <<<"$body")"
request GET "$GLOBAL_API/public/locations/zones/suggestions?text=zzzzqq"
check "5" "Sin coincidencias: lista vacía, sin búsqueda de texto libre" "GET api/public/locations/zones/suggestions?text=zzzzqq" \
  "200 0" "$status $(jq '.suggestions | length' <<<"$body")"
request GET "$GLOBAL_API/public/complexes/by-zone?zoneId=$inaquito_id&size=50"
check "4, 6" "Complejos de la zona, sin distancia" "GET api/public/complexes/by-zone?zoneId={Iñaquito}" \
  "200 ${PREFIX}a ${PREFIX}b ${PREFIX}c ${PREFIX}f false" \
  "$status $(run_subdomains) $(jq '[.complexes[] | has("distanceKm")] | any' <<<"$body")"

# --- CA16: un cambio del propietario llega a la búsqueda -------------------------------------------------------------
save_profile "$token_b" "${PREFIX}b" "Complejo B renombrado $RUN_ID" 3 "$quito_id" "$inaquito_id"
wait_for_catalog "$id_b" display_name "Complejo B renombrado $RUN_ID" >/dev/null
nearby
check "16" "El nombre nuevo se ve en la búsqueda" "PUT b/public-profile → GET api/public/complexes/nearby" \
  "Complejo B renombrado $RUN_ID" "$(jq -r --arg s "${PREFIX}b" '.complexes[] | select(.subdomain == $s) | .name' <<<"$body")"

# --- CA20: desactivar una zona en uso --------------------------------------------------------------------------------
request PUT "$GLOBAL_API/locations/zones/$new_zone_id" "$operator_token" "$(jq -nc --arg n "$renamed_zone" '{name: $n, active: false}')"
check "19, 20" "Desactivar la zona que usa E" "PUT api/locations/zones/{id} active=false" "200 false" "$status $(field '.active | tostring')"
request GET "$GLOBAL_API/public/locations/cities/$quito_id/zones"
check "19" "La lista de app deja de ofrecerla de inmediato" "GET api/public/locations/cities/{Quito}/zones" "0" \
  "$(jq --arg id "$new_zone_id" '[.[] | select(.id == $id)] | length' <<<"$body")"
check "20" "E conserva su zona" "SQL complex_catalog.zone_id de E" "$new_zone_id" "$(catalog_row "$id_e" zone_id)"
nearby
check "20" "E sigue en la búsqueda por cercanía" "GET api/public/complexes/nearby" "1" \
  "$(jq --arg s "${PREFIX}e" '[.complexes[] | select(.subdomain == $s)] | length' <<<"$body")"
request GET "$GLOBAL_API/public/complexes/by-zone?zoneId=$new_zone_id"
check "20" "La zona inactiva ya no se busca" "GET api/public/complexes/by-zone?zoneId={inactiva}" "404 ZONE_NOT_FOUND" "$status $(field .code)"

# --- CA3: un complejo suspendido no aparece --------------------------------------------------------------------------
request GET "$PLATFORM/complexes/$id_c" "$super_token"
request POST "$PLATFORM/complexes/$id_c/status-changes" "$super_token" \
  "$(jq -nc --argjson v "$(field .version)" '{targetStatus: "SUSPENDED", version: $v}')"
check "3" "Suspender C" "POST api/platform/complexes/{C}/status-changes" "200 SUSPENDED" "$status $(field .tenantStatus)"
wait_for_catalog "$id_c" "visible::text" false >/dev/null
nearby
check "3" "C no aparece en cercanos" "GET api/public/complexes/nearby" "${PREFIX}a ${PREFIX}b ${PREFIX}e" "$(run_subdomains)"
request GET "$GLOBAL_API/public/complexes/by-zone?zoneId=$inaquito_id&size=50"
check "3" "C no aparece en su zona" "GET api/public/complexes/by-zone?zoneId={Iñaquito}" "${PREFIX}a ${PREFIX}b ${PREFIX}f" "$(run_subdomains)"

# --- CA12, CA18: detalle y disponibilidad sin sesión ----------------------------------------------------------------
request GET "$(tenant_api "${PREFIX}a")/public/complex"
check "12" "Detalle sin sesión, leído del complejo" "GET a/public/complex" "200 Complejo A $RUN_ID Iñaquito 5" \
  "$status $(field .name) $(field .zone.name) $(jq '.photos | length' <<<"$body")"
check "12, 18" "Sin canchas registradas, el detalle no lista canchas (épica de alta de canchas pendiente)" "GET a/public/complex" "0" \
  "$(jq '.courts | length' <<<"$body")"
request GET "$(tenant_api "${PREFIX}a")/public/courts/$(openssl rand -hex 16 | sed -E 's/(.{8})(.{4})(.{4})(.{4})(.{12})/\1-\2-\3-\4-\5/')/availability?date=$(date -u +%Y-%m-%d)"
check "12" "Disponibilidad de una cancha que no existe" "GET a/public/courts/{id}/availability" "404 COURT_NOT_FOUND" "$status $(field .code)"
request GET "$(tenant_api "${PREFIX}c")/public/complex"
check "3" "El detalle de un complejo suspendido responde como el control de estado" "GET c/public/complex" "403 TENANT_UNAVAILABLE" "$status $(field .code)"

# --- CA17: aislamiento entre complejos ------------------------------------------------------------------------------
photo_of_a="${cover_url##*/}"
request GET "$(tenant_api "${PREFIX}b")/public/complex/photos/$photo_of_a"
check "17" "Una foto de A pedida en el host de B no existe" "GET b/public/complex/photos/{foto de A}" "404 PHOTO_NOT_FOUND" "$status $(field .code)"
request GET "$(tenant_api "${PREFIX}b")/public-profile" "$token_a"
check "17" "La sesión del propietario de A no abre el perfil de B" "GET b/public-profile (token de A)" "401 UNAUTHENTICATED" "$status $(field .code)"

# --- CORS de las lecturas públicas (PLATODO-149) ----------------------------------------------------------------------
curl -s -o /dev/null -D "$WORK_DIR/headers" -H "Origin: http://${PREFIX}a.$ROOT_DOMAIN:$PORT" "$GLOBAL_API/public/locations/cities"
check "8" "app, en el subdominio del complejo, lee las listas del host global" "GET api/public/locations/cities (Origin del complejo)" \
  "*" "$(header Access-Control-Allow-Origin)"
curl -s -o /dev/null -D "$WORK_DIR/headers" -H "Origin: http://${PREFIX}a.$ROOT_DOMAIN:$PORT" "$GLOBAL_API/locations/cities"
check "—" "La administración del catálogo sigue cerrada a otros orígenes" "GET api/locations/cities (Origin del complejo)" \
  "sin CORS" "$([[ -z "$(header Access-Control-Allow-Origin)" ]] && echo "sin CORS" || header Access-Control-Allow-Origin)"

echo
if ((failures > 0)); then
  echo "**$failures de $step pasos fallaron.**"
  exit 1
fi
echo "**Los $step pasos pasaron.**"
