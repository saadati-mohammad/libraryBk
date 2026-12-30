#!/usr/bin/env bash
# Shared MySQL connection parser for backup/restore scripts.
set -Eeuo pipefail

: "${DB_URL:?Set DB_URL to a jdbc:mysql://host:port/database URL}"
: "${DB_USERNAME:?Set DB_USERNAME for the backup/restore account}"
: "${DB_PASSWORD:?Set DB_PASSWORD in the backend secret store}"

if [[ ! "${DB_URL}" =~ ^jdbc:mysql://(\[[0-9A-Fa-f:.]+\]|[A-Za-z0-9._-]+)(:([0-9]{1,5}))?/([A-Za-z0-9_$-]+)([?;].*)?$ ]]; then
  echo "DB_URL must be a supported jdbc:mysql://host[:port]/database URL." >&2
  exit 64
fi

MYSQL_HOST="${BASH_REMATCH[1]}"
MYSQL_PORT="${BASH_REMATCH[3]:-3306}"
MYSQL_DATABASE="${BASH_REMATCH[4]}"

if (( MYSQL_PORT < 1 || MYSQL_PORT > 65535 )); then
  echo "DB_URL contains an invalid MySQL port." >&2
  exit 64
fi
if [[ "${DB_USERNAME}" == *$'\n'* || "${DB_PASSWORD}" == *$'\n'* || "${DB_USERNAME}" == *$'\r'* || "${DB_PASSWORD}" == *$'\r'* ]]; then
  echo "Database credentials must not contain newline characters." >&2
  exit 64
fi

escape_mysql_option() {
  local value="$1"
  value="${value//\\/\\\\}"
  value="${value//\"/\\\"}"
  printf '%s' "$value"
}

MYSQL_CLIENT_CNF="$(mktemp "${TMPDIR:-/tmp}/library-mysql-client.XXXXXX")"
chmod 600 "$MYSQL_CLIENT_CNF"
{
  printf '[client]\n'
  printf 'host="%s"\n' "$(escape_mysql_option "$MYSQL_HOST")"
  printf 'port=%s\n' "$MYSQL_PORT"
  printf 'user="%s"\n' "$(escape_mysql_option "$DB_USERNAME")"
  printf 'password="%s"\n' "$(escape_mysql_option "$DB_PASSWORD")"
  printf 'default-character-set=utf8mb4\n'
} > "$MYSQL_CLIENT_CNF"
