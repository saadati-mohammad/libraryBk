#!/usr/bin/env bash
set -euo pipefail
# Generates TypeScript client from OpenAPI spec.
# Usage: ./scripts/generate-ts-client.sh http://localhost:8079/v3/api-docs ./generated-client
SPEC_URL="${1:-http://localhost:8079/v3/api-docs}"
OUT_DIR="${2:-./generated-client}"
npx --yes @openapitools/openapi-generator-cli generate -i "$SPEC_URL" -g typescript-axios -o "$OUT_DIR"
echo "Generated TS client in $OUT_DIR"
