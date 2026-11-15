#!/usr/bin/env bash
# Seeds demo receipts into the local compose Postgres. Usage: ./scripts/seed-local.sh [user-id]
set -euo pipefail
cd "$(dirname "$0")/.."
USER_ID=${1:-test-user}
docker compose exec -T postgres psql -U postgres -v "user_id=$USER_ID" -f - < scripts/seed-local.sql
echo "Try: curl -H 'X-User-Id: $USER_ID' 'localhost:8080/expenses?month=$(date +%Y-%m)'"
