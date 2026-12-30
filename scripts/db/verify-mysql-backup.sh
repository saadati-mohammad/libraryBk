#!/usr/bin/env bash
set -Eeuo pipefail
umask 077

if [[ $# -ne 1 ]]; then
  echo "Usage: bash scripts/db/verify-mysql-backup.sh <backup-file>" >&2
  exit 64
fi
BACKUP_FILE="$(realpath -- "$1")"
if [[ ! -f "$BACKUP_FILE" || ! -f "$BACKUP_FILE.sha256" ]]; then
  echo "Backup file or checksum sidecar is missing." >&2
  exit 66
fi

sha256sum --check "$BACKUP_FILE.sha256"

case "$BACKUP_FILE" in
  *.sql.gz.age)
    : "${AGE_IDENTITY_FILE:?Set AGE_IDENTITY_FILE to the private age identity file}"
    if [[ ! -f "$AGE_IDENTITY_FILE" ]]; then
      echo "AGE_IDENTITY_FILE does not exist." >&2
      exit 66
    fi
    command -v age >/dev/null 2>&1 || { echo "Install age." >&2; exit 69; }
    age --decrypt --identity "$AGE_IDENTITY_FILE" "$BACKUP_FILE" | gzip --test
    ;;
  *.sql.gz)
    gzip --test "$BACKUP_FILE"
    ;;
  *)
    echo "Unsupported backup format." >&2
    exit 64
    ;;
esac

echo "Checksum and compressed stream are valid. This does not prove that a database restore succeeds."
