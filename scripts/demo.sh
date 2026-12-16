#!/usr/bin/env bash
# End-to-end demo: proves the correct transaction rolls back and the wrong one leaks an orphan order.
# Prerequisites: docker compose up -d, and the Spring Boot app running on http://localhost:8080
set -euo pipefail

APP="http://localhost:8080"
PGFAULT="http://localhost:6433"
TOKEN="demo-token"
DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

step() { printf '\n\033[1m%s\033[0m\n' "$1"; }

step "1) Reset tables and remove any old rule"
curl -s -X DELETE -H "authorization: Bearer $TOKEN" "$PGFAULT/v1/rules/drop-payment-insert" >/dev/null || true
curl -s -X DELETE "$APP/api/state" >/dev/null

step "2) Baseline (no fault): correct and wrong both succeed"
curl -s -X POST "$APP/api/checkout/correct?customerId=baseline-correct&amount=10.00" >/dev/null
curl -s -X POST "$APP/api/checkout/wrong?customerId=baseline-wrong&amount=10.00" >/dev/null
curl -s "$APP/api/state"; echo
curl -s -X DELETE "$APP/api/state" >/dev/null

step "3) Install pgFault rule: drop INSERT INTO payments"
curl -s -X POST "$PGFAULT/v1/rules" \
  -H "authorization: Bearer $TOKEN" \
  -H "content-type: application/json" \
  -d @"$DIR/pgfault/drop-payment-insert.json" >/dev/null

step "4) CORRECT flow (single @Transactional) under fault"
curl -s -w '\nHTTP %{http_code}\n' -X POST "$APP/api/checkout/correct?customerId=alice&amount=100.00"
echo "DB state after correct flow:"
curl -s "$APP/api/state"; echo

step "5) WRONG flow (self-invoked @Transactional) under fault"
curl -s -w '\nHTTP %{http_code}\n' -X POST "$APP/api/checkout/wrong?customerId=bob&amount=50.00"
echo "DB state after wrong flow:"
curl -s "$APP/api/state"; echo

step "6) pgFault decisions"
curl -s -H "authorization: Bearer $TOKEN" "$PGFAULT/v1/decisions"; echo
