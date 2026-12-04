#!/usr/bin/env bash
set -euo pipefail
: "${GITHUB_ENV:?Run this helper from GitHub Actions}"

for name in DB_PASSWORD RABBIT_PASSWORD OPS_KEY FULFILLMENT_KEY PURCHASING_KEY; do
  value=$(openssl rand -hex 24)
  printf '::add-mask::%s\n' "$value"
  printf '%s=%s\n' "$name" "$value" >> "$GITHUB_ENV"
done
printf 'COMPOSE_PROJECT_NAME=smart-inventory-%s-%s\n' "$GITHUB_RUN_ID" "$GITHUB_JOB" >> "$GITHUB_ENV"
