#!/usr/bin/env bash
# End-to-end smoke test для lottery-backend.
# Запуск:
#   bash scripts/smoke-e2e.sh
# Предусловие: docker compose up -d уже отработал и API отвечает на http://localhost:8080.
# Скрипт сам ждёт, пока /healthz станет ok.

set -Eeuo pipefail

BASE="${BASE_URL:-http://localhost:8080}"
ADMIN_USER="${ADMIN_USERNAME:-admin}"
ADMIN_PASS="${ADMIN_PASSWORD:-admin123}"

# уникальное имя пользователя на каждый прогон, чтобы тесты были идемпотентны
RND="$(date +%s)"
USER_NAME="user_${RND}"
USER_PASS="secret123"

red()    { printf '\033[31m%s\033[0m\n' "$*"; }
green()  { printf '\033[32m%s\033[0m\n' "$*"; }
yellow() { printf '\033[33m%s\033[0m\n' "$*"; }
bold()   { printf '\033[1m%s\033[0m\n' "$*"; }

require() {
    command -v "$1" >/dev/null 2>&1 || { red "missing dependency: $1"; exit 1; }
}
require curl
require jq

# ---------------------------------------------------------------- helpers
http() {
    # http <expected_status> <method> <path> [auth_token] [json_body]
    local expect="$1"; shift
    local method="$1"; shift
    local path="$1"; shift
    local token="${1:-}"; shift || true
    local body="${1:-}"; shift || true

    local args=(-sS -o /tmp/lb_resp.json -w '%{http_code}' -X "$method" "$BASE$path"
                -H 'Accept: application/json')
    if [[ -n "$token" ]]; then args+=(-H "Authorization: Bearer $token"); fi
    if [[ -n "$body"  ]]; then args+=(-H 'Content-Type: application/json' -d "$body"); fi

    local code; code=$(curl "${args[@]}" || true)
    if [[ "$code" != "$expect" ]]; then
        red "FAIL  $method $path -> expected $expect, got $code"
        cat /tmp/lb_resp.json || true; echo
        exit 1
    fi
    green "OK    $method $path  ($code)"
}

# ---------------------------------------------------------------- 0. health
bold "0) wait for backend"
for i in $(seq 1 60); do
    if curl -fsS "$BASE/healthz" >/dev/null 2>&1; then green "  /healthz ok"; break; fi
    if [[ $i -eq 60 ]]; then red "  backend never became healthy"; exit 1; fi
    sleep 1
done

# ---------------------------------------------------------------- 1. admin login
bold "1) admin login"
http 200 POST /api/auth/login "" "{\"username\":\"$ADMIN_USER\",\"password\":\"$ADMIN_PASS\"}"
ADMIN_TOKEN=$(jq -r .token /tmp/lb_resp.json)
[[ "$ADMIN_TOKEN" != "null" && -n "$ADMIN_TOKEN" ]] || { red "no admin token"; exit 1; }

# ---------------------------------------------------------------- 2. user register
bold "2) register user $USER_NAME"
http 201 POST /api/auth/register "" "{\"username\":\"$USER_NAME\",\"password\":\"$USER_PASS\"}"
USER_TOKEN=$(jq -r .token /tmp/lb_resp.json)
USER_ID=$(jq -r .user.id /tmp/lb_resp.json)
[[ "$USER_TOKEN" != "null" && -n "$USER_TOKEN" ]] || { red "no user token"; exit 1; }

# повторная регистрация → 409
bold "  duplicate register → 409"
http 409 POST /api/auth/register "" "{\"username\":\"$USER_NAME\",\"password\":\"$USER_PASS\"}"

# ---------------------------------------------------------------- 3. admin creates draw 6/49
bold "3) admin creates draw 6/49"
DRAW_BODY='{"title":"Smoke draw","description":"6 of 49","ticketPrice":100,"prizePerWinner":1000000,"combinationSize":6,"maxNumber":49}'
http 201 POST /api/draws "$ADMIN_TOKEN" "$DRAW_BODY"
DRAW_ID=$(jq -r .id /tmp/lb_resp.json)
STATUS=$(jq -r .status /tmp/lb_resp.json)
[[ "$STATUS" == "CREATED" ]] || { red "expected status=CREATED, got $STATUS"; exit 1; }

# ---------------------------------------------------------------- 4. user buy on CREATED → 409
bold "4) user tries to buy on CREATED draw (should fail with 409)"
http 409 POST "/api/draws/$DRAW_ID/tickets" "$USER_TOKEN" '{"numbers":[1,2,3,4,5,6]}'

# ---------------------------------------------------------------- 5. activate
bold "5) admin activates draw"
http 200 POST "/api/draws/$DRAW_ID/activate" "$ADMIN_TOKEN"
STATUS=$(jq -r .status /tmp/lb_resp.json)
[[ "$STATUS" == "ACTIVE" ]] || { red "expected status=ACTIVE, got $STATUS"; exit 1; }

# повторная активация → 409
bold "  re-activate ACTIVE → 409"
http 409 POST "/api/draws/$DRAW_ID/activate" "$ADMIN_TOKEN"

# ---------------------------------------------------------------- 6. validation
bold "6) validation: wrong size / out of range / duplicates"
http 400 POST "/api/draws/$DRAW_ID/tickets" "$USER_TOKEN" '{"numbers":[1,2,3]}'              # too few
http 400 POST "/api/draws/$DRAW_ID/tickets" "$USER_TOKEN" '{"numbers":[1,2,3,4,5,99]}'       # out of range
http 400 POST "/api/draws/$DRAW_ID/tickets" "$USER_TOKEN" '{"numbers":[1,1,2,3,4,5]}'        # duplicate

# ---------------------------------------------------------------- 7. buy ticket
bold "7) user buys a ticket"
http 201 POST "/api/draws/$DRAW_ID/tickets" "$USER_TOKEN" '{"numbers":[3,7,12,18,25,42]}'
TICKET_ID=$(jq -r .id /tmp/lb_resp.json)
TSTATUS=$(jq -r .status /tmp/lb_resp.json)
[[ "$TSTATUS" == "PENDING_RESULT" ]] || { red "expected ticket=PENDING_RESULT, got $TSTATUS"; exit 1; }

# my tickets
bold "  GET /api/tickets/me"
http 200 GET /api/tickets/me "$USER_TOKEN"
COUNT=$(jq 'length' /tmp/lb_resp.json)
[[ "$COUNT" -ge 1 ]] || { red "expected >=1 ticket, got $COUNT"; exit 1; }

# чужой пользователь не должен видеть наш билет
bold "  foreign user gets 404 on our ticket"
RND2="${RND}_b"
http 201 POST /api/auth/register "" "{\"username\":\"foreign_${RND2}\",\"password\":\"secret123\"}"
FOREIGN_TOKEN=$(jq -r .token /tmp/lb_resp.json)
http 404 GET "/api/tickets/$TICKET_ID" "$FOREIGN_TOKEN"

# ---------------------------------------------------------------- 8. close draw
bold "8) admin closes draw → result generated, ticket resolved"
http 200 POST "/api/draws/$DRAW_ID/close" "$ADMIN_TOKEN"
DSTATUS=$(jq -r .draw.status /tmp/lb_resp.json)
[[ "$DSTATUS" == "COMPLETED" ]] || { red "expected draw=COMPLETED, got $DSTATUS"; exit 1; }
TOTAL=$(jq -r .totalTickets /tmp/lb_resp.json)
WINNERS=$(jq -r .totalWinners /tmp/lb_resp.json)
yellow "  totalTickets=$TOTAL, totalWinners=$WINNERS"

# проверяем, что билет переведён в WIN или LOSE
http 200 GET "/api/tickets/$TICKET_ID" "$USER_TOKEN"
TFINAL=$(jq -r .status /tmp/lb_resp.json)
[[ "$TFINAL" == "WIN" || "$TFINAL" == "LOSE" ]] || { red "ticket final status invalid: $TFINAL"; exit 1; }
green "  ticket resolved: $TFINAL"

# повторное закрытие → 409
bold "  re-close COMPLETED → 409"
http 409 POST "/api/draws/$DRAW_ID/close" "$ADMIN_TOKEN"

# ---------------------------------------------------------------- 9. history
bold "9) GET /api/draws/history"
http 200 GET /api/draws/history ""
COMPLETED_IDS=$(jq -r '.[].id' /tmp/lb_resp.json)
echo "$COMPLETED_IDS" | grep -q "^$DRAW_ID$" || { red "draw $DRAW_ID not in history"; exit 1; }
green "  draw $DRAW_ID is in history"

# ---------------------------------------------------------------- 10. reports
bold "10) admin reports"
http 200 GET /api/reports/draws.json "$ADMIN_TOKEN"
ROWS=$(jq 'length' /tmp/lb_resp.json)
yellow "  draws.json rows=$ROWS"

bold "  CSV report"
HTTP_CODE=$(curl -sS -o /tmp/draws.csv -w '%{http_code}' -H "Authorization: Bearer $ADMIN_TOKEN" "$BASE/api/reports/draws.csv")
[[ "$HTTP_CODE" == "200" ]] || { red "csv FAIL $HTTP_CODE"; exit 1; }
head -1 /tmp/draws.csv | grep -q "^id,title,status," || { red "csv header malformed"; exit 1; }
green "  csv ok"

# ---------------------------------------------------------------- 11. cancel scenario
bold "11) cancel scenario: create + activate + buy + cancel"
http 201 POST /api/draws "$ADMIN_TOKEN" "$DRAW_BODY"
D2=$(jq -r .id /tmp/lb_resp.json)
http 200 POST "/api/draws/$D2/activate" "$ADMIN_TOKEN"
http 201 POST "/api/draws/$D2/tickets" "$USER_TOKEN" '{"numbers":[1,2,3,4,5,6]}'
T2=$(jq -r .id /tmp/lb_resp.json)
http 200 POST "/api/draws/$D2/cancel" "$ADMIN_TOKEN"
DSTATUS=$(jq -r .status /tmp/lb_resp.json)
[[ "$DSTATUS" == "CANCELLED" ]] || { red "expected draw=CANCELLED, got $DSTATUS"; exit 1; }
http 200 GET "/api/tickets/$T2" "$USER_TOKEN"
TFINAL=$(jq -r .status /tmp/lb_resp.json)
[[ "$TFINAL" == "CANCELLED" ]] || { red "expected ticket=CANCELLED, got $TFINAL"; exit 1; }
green "  draw + ticket -> CANCELLED"

# ---------------------------------------------------------------- 12. role-guard
bold "12) role-guard: USER cannot create draw"
http 403 POST /api/draws "$USER_TOKEN" "$DRAW_BODY"

bold "13) auth required on protected endpoints"
http 401 GET /api/tickets/me ""

green ""
green "============================================================"
green " ALL E2E SCENARIOS PASSED"
green "============================================================"
