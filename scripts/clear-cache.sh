#!/usr/bin/env sh
set -eu
BASE_URL="${BASE_URL:-http://localhost:8080}"
curl -fsS -X POST "$BASE_URL/api/admin/cache/clear"
printf "\n"

