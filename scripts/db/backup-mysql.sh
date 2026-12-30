#!/usr/bin/env bash
set -Eeuo pipefail
umask 077

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
# shellcheck source=mysql-env.sh
source "$SCRIPT_DIR/mysql-env.sh"

MYSQL_DUMP_BIN="$(command -v mysqldump || command -v mariadb-dump || true)"
if [[ -z "$MYSQL_DUMP_BIN" ]]; then
  echo "Install the MySQL or MariaDB client tools (mysqldump/mariadb-dump)." >&2
  exit 69
fi

BACKUP_DIR="${BACKUP_DIR:-${HOME}/library-backups}"
BACKUP_RETENTION_DAYS="${BACKUP_RETENTION_DAYS:-14}"
BACKUP_ENCRYPTION_REQUIRED="${BACKUP_ENCRYPTION_REQUIRED:-true}"
BACKUP_AGE_RECIPIENT="${BACKUP_AGE_RECIPIENT:-}"

if [[ ! "$BACKUP_RETENTION_DAYS" =~ ^[0-9]+$ ]]; then
  echo "BACKUP_RETENTION_DAYS must be a non-negative integer." >&2
  exit 64
fi
if [[ "$BACKUP_ENCRYPTION_REQUIRED" == "true" && -z "$BACKUP_AGE_RECIPIENT" ]]; then
  echo "BACKUP_AGE_RECIPIENT is required because backup encryption is enabled." >&2
  exit 64
fi
if [[ -n "$BACKUP_AGE_RECIPIENT" ]] && ! command -v age >/dev/null 2>&1; then
  echo "Install age to encrypt database backups." >&2
  exit 69
fi

mkdir -p "$BACKUP_DIR"
BACKUP_DIR="$(cd -- "$BACKUP_DIR" && pwd -P)"
chmod 700 "$BACKUP_DIR"

STAMP="$(date -u +%Y%m%dT%H%M%SZ)"
if [[ -n "$BACKUP_AGE_RECIPIENT" ]]; then
  FILE_NAME="library-${STAMP}-$$.sql.gz.age"
else
  FILE_NAME="library-${STAMP}-$$.sql.gz"
fi
FINAL_FILE="$BACKUP_DIR/$FILE_NAME"
TEMP_FILE="$(mktemp "$BACKUP_DIR/.library-backup.XXXXXX")"

cleanup() {
  rm -f "$TEMP_FILE" "$MYSQL_CLIENT_CNF"
}
trap cleanup EXIT

DUMP_ARGS=(
  "--defaults-extra-file=$MYSQL_CLIENT_CNF"
  --single-transaction
  --quick
  --routines
  --triggers
  --events
  --hex-blob
  --default-character-set=utf8mb4
  --databases "$MYSQL_DATABASE"
)

if [[ -n "$BACKUP_AGE_RECIPIENT" ]]; then
  "$MYSQL_DUMP_BIN" "${DUMP_ARGS[@]}" | gzip -c | age -r "$BACKUP_AGE_RECIPIENT" > "$TEMP_FILE"
else
  "$MYSQL_DUMP_BIN" "${DUMP_ARGS[@]}" | gzip -c > "$TEMP_FILE"
fi

mv -- "$TEMP_FILE" "$FINAL_FILE"
sha256sum "$FINAL_FILE" > "$FINAL_FILE.sha256"
chmod 600 "$FINAL_FILE" "$FINAL_FILE.sha256"

# Retention runs only after a new backup and its checksum have been created.
find "$BACKUP_DIR" -maxdepth 1 -type f \
  \( -name 'library-*.sql.gz' -o -name 'library-*.sql.gz.age' -o -name 'library-*.sql.gz.sha256' -o -name 'library-*.sql.gz.age.sha256' \) \
  -mtime "+$BACKUP_RETENTION_DAYS" -delete

rm -f "$MYSQL_CLIENT_CNF"
trap - EXIT
printf 'Backup created: %s\n' "$FINAL_FILE"
printf 'Checksum: %s.sha256\n' "$FINAL_FILE"
printf 'Reminder: copy this file and checksum to a separate durable/off-site destination.\n'
