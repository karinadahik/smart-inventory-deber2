#!/usr/bin/env bash
# SAT automatizado (docs/sat.md): recibir/consultar stock -> reservar (FEFO) -> idempotencia -> alerta -> dashboard.
# Uso: BASE_URL=http://localhost:8080 OPS_KEY=... FULFILLMENT_KEY=... bash scripts/sat.sh
set -euo pipefail
BASE_URL="${BASE_URL:-http://localhost:8080}"
OPS_KEY="${OPS_KEY:-dev-ops-key}"
FULFILLMENT_KEY="${FULFILLMENT_KEY:-dev-fulfillment-key}"
PURCHASING_KEY="${PURCHASING_KEY:-dev-purchasing-key}"
KEY="sat-$(date +%s)-$RANDOM"
pass() { echo "PASS  $1"; }
fail() { echo "FAIL  $1  (esperado: $2, observado: $3)"; exit 1; }
expect() { [ "$2" = "$3" ] && pass "$1" || fail "$1" "$2" "$3"; }

sat_tmp=$(mktemp -d)
trap 'rm -f -- "$sat_tmp"/{inventory,created,replay,headers,before,after,insufficient,receipt}; rmdir -- "$sat_tmp"' EXIT
inventory_url="$BASE_URL/api/v1/inventory?sku=SKU-1001&location=BOD-UIO&sort=expiresOn&size=100"

stock_snapshot() {
  local code
  code=$(curl -sS -o "$1" -w '%{http_code}' -H "X-Api-Key: $OPS_KEY" "$inventory_url")
  [ "$code" = 200 ] || fail "consulta de stock" 200 "$code"
}

reserved_by_lot() {
  jq -ce '
    select((.items | length) > 0 and .totalItems == (.items | length)
      and all(.items[];
        (.lotCode | type == "string" and length > 0)
        and (.reserved | type == "number" and . >= 0)))
    | .items | map({lotCode, reserved}) | sort_by(.lotCode)
  ' "$1"
}

# SAT-0: receipt adds physical stock and is projected through RabbitMQ.
stock_snapshot "$sat_tmp/inventory"
receipt_body=$(jq -ce '.items[] | select(.lotCode == "L-C") | {sku, location, lotCode, expiresOn, quantity: 10}' "$sat_tmp/inventory")
previous_physical=$(jq -er '.items[] | select(.lotCode == "L-C") | .physical' "$sat_tmp/inventory")
for expected in 201 200; do
  code=$(curl -sS -o "$sat_tmp/receipt" -w '%{http_code}' -X POST \
    -H "X-Api-Key: $OPS_KEY" -H "Idempotency-Key: $KEY-receive" -H 'Content-Type: application/json' \
    -d "$receipt_body" "$BASE_URL/api/v1/inventory/receipts")
  expect "SAT-0 recepcion => $expected" "$expected" "$code"
  receipt_id=$(jq -er '.receiptId | strings | select(length > 0)' "$sat_tmp/receipt")
  if [[ "$expected" == 201 ]]; then
    first_receipt_id=$receipt_id
  else
    expect "SAT-0 mismo ID al repetir recepcion" "$first_receipt_id" "$receipt_id"
  fi
done
stock_snapshot "$sat_tmp/inventory"
expect "SAT-0 stock fisico aumenta una vez" "$((previous_physical + 10))" \
  "$(jq -er '.items[] | select(.lotCode == "L-C") | .physical' "$sat_tmp/inventory")"
seen=0
for i in $(seq 1 15); do
  if curl -fsS -H "X-Api-Key: $OPS_KEY" "$BASE_URL/api/v1/dashboard/inventory" \
    | jq -e --arg id "$receipt_id" 'any(.stockReceipts[]; .receiptId == $id and .sku == "SKU-1001" and .quantity == 10)' >/dev/null; then
    seen=1
    break
  fi
  sleep 1
done
expect "SAT-0 dashboard recibio evento de stock" 1 "$seen"

# SAT-1 consulta de stock (US-01)
stock_snapshot "$sat_tmp/inventory"
pass "SAT-1 GET inventory => 200"
jq -e '
  .page == 0 and .size == 100
  and (.items | type == "array" and length > 0)
  and .totalItems == (.items | length)
  and all(.items[];
    .sku == "SKU-1001" and .location == "BOD-UIO"
    and (.lotCode | type == "string" and length > 0)
    and ([.physical, .reserved, .available] | all(.[]; type == "number" and . >= 0))
    and .available == (.physical - .reserved))
' "$sat_tmp/inventory" >/dev/null \
  && pass "SAT-1 pagina y cantidades por lote" \
  || fail "SAT-1 pagina y cantidades por lote" "pagina y saldos validos" "respuesta incoherente"

# SAT-2 sin credenciales => 401 ; sin scope => 403
code=$(curl -s -o /dev/null -w '%{http_code}' "$BASE_URL/api/v1/inventory")
expect "SAT-2a sin X-Api-Key => 401" 401 "$code"
code=$(curl -s -o /dev/null -w '%{http_code}' -X POST -H "X-Api-Key: $OPS_KEY" -H "Idempotency-Key: $KEY-x" \
       -H 'Content-Type: application/json' -d '{"sku":"SKU-1001","location":"BOD-UIO","quantity":1,"destination":"X"}' \
       "$BASE_URL/api/v1/reservations")
expect "SAT-2b ops-console sin scope reserve => 403" 403 "$code"

# SAT-3 reserva FEFO (US-02)
body='{"sku":"SKU-1001","location":"BOD-UIO","quantity":35,"destination":"PEDIDO-SAT"}'
code=$(curl -s -o "$sat_tmp/created" -w '%{http_code}' -X POST -H "X-Api-Key: $FULFILLMENT_KEY" \
       -H "Idempotency-Key: $KEY" -H 'Content-Type: application/json' -d "$body" "$BASE_URL/api/v1/reservations")
expect "SAT-3 POST reservations => 201" 201 "$code"
jq -e '[.lines[] | {lotCode, quantity}] == [{"lotCode":"L-B","quantity":30},{"lotCode":"L-A","quantity":5}]' \
  "$sat_tmp/created" >/dev/null || fail "SAT-3 FEFO" "L-B:30, L-A:5" "asignacion distinta"
pass "SAT-3 FEFO excluye el lote vencido y distribuye 35 unidades"

# SAT-4 repetir la misma peticion => 200 y misma reserva (US-02 idempotencia)
stock_snapshot "$sat_tmp/before"
before=$(reserved_by_lot "$sat_tmp/before") \
  || fail "SAT-4 saldo antes del replay" "lotes y saldos validos" "respuesta incoherente"
initial_reserved=$(jq -er '[.items[].reserved] | add' "$sat_tmp/inventory")
reserved_after_create=$(jq -er '[.items[].reserved] | add' "$sat_tmp/before")
expect "SAT-3 actualizacion de stock reservado" 35 "$((reserved_after_create - initial_reserved))"
available_after_create=$(jq -er '[.items[].available] | add' "$sat_tmp/before")
code=$(curl -s -D "$sat_tmp/headers" -o "$sat_tmp/replay" -w '%{http_code}' -X POST -H "X-Api-Key: $FULFILLMENT_KEY" \
       -H "Idempotency-Key: $KEY" -H 'Content-Type: application/json' -d "$body" "$BASE_URL/api/v1/reservations")
expect "SAT-4a replay => 200" 200 "$code"
created_id=$(jq -er '.reservationId | strings | select(length > 0)' "$sat_tmp/created") \
  || fail "SAT-4b reserva original" "ID no vacio" "ausente o invalido"
replay_id=$(jq -er '.reservationId | strings | select(length > 0)' "$sat_tmp/replay") \
  || fail "SAT-4b replay" "ID no vacio" "ausente o invalido"
expect "SAT-4b misma reservationId" "$created_id" "$replay_id"
replay_header=$(awk 'tolower($1) == "idempotent-replay:" { sub(/\r$/, ""); print $2 }' "$sat_tmp/headers")
expect "SAT-4c cabecera Idempotent-Replay" true "$replay_header"
stock_snapshot "$sat_tmp/after"
after=$(reserved_by_lot "$sat_tmp/after") \
  || fail "SAT-4 saldo despues del replay" "lotes y saldos validos" "respuesta incoherente"
expect "SAT-4d stock reservado por lote sin cambios" "$before" "$after"

# SAT-5 stock insuficiente => 409 con problem+json
code=$(curl -s -o "$sat_tmp/insufficient" -w '%{http_code}' -X POST -H "X-Api-Key: $FULFILLMENT_KEY" \
       -H "Idempotency-Key: $KEY-big" -H 'Content-Type: application/json' \
       -d '{"sku":"SKU-1001","location":"BOD-UIO","quantity":99999,"destination":"X"}' "$BASE_URL/api/v1/reservations")
expect "SAT-5 stock insuficiente => 409" 409 "$code"
expect "SAT-5b code INSUFFICIENT_STOCK" INSUFFICIENT_STOCK "$(jq -r .code "$sat_tmp/insufficient")"
stock_snapshot "$sat_tmp/after"
expect "SAT-5c saldo intacto" "$before" "$(reserved_by_lot "$sat_tmp/after")"

# SAT-6 dashboard actualizado por el consumidor (consistencia eventual: reintentar hasta 15 s)
ok=0
for i in $(seq 1 15); do
  if curl -fsS -H "X-Api-Key: $OPS_KEY" "$BASE_URL/api/v1/dashboard/inventory" \
    | jq -e --arg id "$created_id" --argjson available "$available_after_create" 'any(.items[];
        .sku == "SKU-1001" and .lastReservationId == $id and .lastStatus == "CONFIRMED"
        and .destination == "PEDIDO-SAT" and .inventoryFulfillmentMilestone == "STOCK_RESERVED"
        and .orderId == $id and .orderInventoryStatus == "STOCK_RESERVED"
        and .availableNow == $available
        and (.lastUpdatedAt | type == "string" and length > 0)
        and (.dataAgeMs | type == "number" and . >= 0)
        and (.processingDelayMs | type == "number" and . >= 0 and . <= 15000)
        and .stale == false)' >/dev/null; then
    ok=1
    break
  fi
  sleep 1
done
[ "$ok" = 1 ] && pass "SAT-6 dashboard refleja reserva vigente y demora" || fail "SAT-6 dashboard" "reserva de esta corrida en <= 15 s" "ausente o incoherente"

# SAT-7 reposicion (US-03): SKU-2002 tiene 25 u. y punto de reorden 20; reservar 10 lo deja en 15 (< 20).
code=$(curl -s -o /dev/null -w '%{http_code}' -X POST -H "X-Api-Key: $FULFILLMENT_KEY" -H "Idempotency-Key: $KEY-s2" \
       -H 'Content-Type: application/json' -d '{"sku":"SKU-2002","location":"BOD-UIO","quantity":10,"destination":"PEDIDO-SAT"}' \
       "$BASE_URL/api/v1/reservations")
expect "SAT-7a nueva reserva SKU-2002" 201 "$code"
sid=""
for i in $(seq 1 15); do
  sid=$(curl -s -H "X-Api-Key: $OPS_KEY" "$BASE_URL/api/v1/replenishment/suggestions?status=OPEN&sku=SKU-2002" | jq -r '.[0].id // empty')
  [ -n "$sid" ] && break
  sleep 1
done
[ -n "$sid" ] && pass "SAT-7b sugerencia OPEN para SKU-2002" || fail "SAT-7b sugerencia" "OPEN" "ninguna"
n=$(curl -s -H "X-Api-Key: $OPS_KEY" "$BASE_URL/api/v1/replenishment/suggestions?status=OPEN&sku=SKU-2002" | jq 'length')
expect "SAT-7c una sola sugerencia abierta (sin duplicados)" 1 "$n"

# SAT-8 aprobar: 200 la primera vez, 409 la segunda (transicion invalida)
code=$(curl -s -o /dev/null -w '%{http_code}' -X POST -H "X-Api-Key: $PURCHASING_KEY" "$BASE_URL/api/v1/replenishment/suggestions/$sid/approve")
expect "SAT-8a approve => 200" 200 "$code"
code=$(curl -s -o /dev/null -w '%{http_code}' -X POST -H "X-Api-Key: $PURCHASING_KEY" "$BASE_URL/api/v1/replenishment/suggestions/$sid/approve")
expect "SAT-8b approve repetido => 409" 409 "$code"
echo "SAT completado: $(date -u +%FT%TZ)"
