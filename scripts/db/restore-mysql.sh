#!/usr/bin/env bash
set -Eeuo pipefail
umask 077

if [[ $# -ne 3 || "$2" != "--confirm-target" ]]; then
  echo "Usage: bash scripts/db/restore-mysql.sh <backup-file> --confirm-target <host/database>" >&2
  exit 64
fi

SCRIPT_DIR="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
# shellcheck source=mysql-env.sh
source "$SCRIPT_DIR/mysql-env.sh"

BACKUP_FILE="$(realpath -- "$1")"
CONFIRMED_TARGET="$3"
ACTUAL_TARGET="${MYSQL_HOST}/${MYSQL_DATABASE}"
if [[ "$CONFIRMED_TARGET" != "$ACTUAL_TARGET" ]]; then
  echo "Target confirmation mismatch. Expected exactly: $ACTUAL_TARGET" >&2
  exit 64
fi
if [[ "${SPRING_PROFILES_ACTIVE:-}" == *production* && "${RESTORE_ALLOW_PRODUCTION:-false}" != "true" ]]; then
  echo "Production restore is blocked. Set RESTORE_ALLOW_PRODUCTION=true only after approved change control." >&2
  exit 77
fi

"$SCRIPT_DIR/verify-mysql-backup.sh" "$BACKUP_FILE"
MYSQL_BIN="$(command -v mysql || command -v mariadb || true)"
if [[ -z "$MYSQL_BIN" ]]; then
  echo "Install the MySQL or MariaDB client tools." >&2
  exit 69
fi

echo "DESTRUCTIVE OPERATION: restoring into $ACTUAL_TARGET."
echo "Take and verify a fresh backup of the current target before proceeding."
read -r -p "Type the exact target [$ACTUAL_TARGET] to continue: " typed_target
if [[ "$typed_target" != "$ACTUAL_TARGET" ]]; then
  echo "Restore cancelled." >&2
  exit 77
fi

cleanup() { rm -f "$MYSQL_CLIENT_CNF"; }
trap cleanup EXIT

case "$BACKUP_FILE" in
  *.sql.gz.age)
    : "${AGE_IDENTITY_FILE:?Set AGE_IDENTITY_FILE to the private age identity file}"
    age --decrypt --identity "$AGE_IDENTITY_FILE" "$BACKUP_FILE" | gzip --decompress --stdout | "$MYSQL_BIN" "--defaults-extra-file=$MYSQL_CLIENT_CNF"
    ;;
  *.sql.gz)
    gzip --decompress --stdout "$BACKUP_FILE" | "$MYSQL_BIN" "--defaults-extra-file=$MYSQL_CLIENT_CNF"
    ;;
esac

echo "Restore command completed. Run application-level integrity checks and reconciliation before reopening traffic."
