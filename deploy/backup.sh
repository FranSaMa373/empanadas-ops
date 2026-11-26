#!/usr/bin/env bash
# Daily Postgres dump with retention. Runs inside the "backup" service (postgres:18 image).
#   backup.sh loop  -> dump every day at $BACKUP_AT (default 03:30, container TZ)
#   backup.sh now   -> one dump right away (manual: docker compose ... exec backup backup.sh now)
# Env: PGHOST, POSTGRES_USER, POSTGRES_PASSWORD, POSTGRES_DB, BACKUP_DIR, BACKUP_KEEP.
set -euo pipefail
# Dumps hold every password hash and salary: readable only by the owner (root), never world-readable.
umask 077

BACKUP_DIR="${BACKUP_DIR:-/backups}"
BACKUP_KEEP="${BACKUP_KEEP:-14}"
BACKUP_AT="${BACKUP_AT:-03:30}"
export PGUSER="${POSTGRES_USER:?POSTGRES_USER is required}"
export PGPASSWORD="${POSTGRES_PASSWORD:?POSTGRES_PASSWORD is required}"
export PGDATABASE="${POSTGRES_DB:?POSTGRES_DB is required}"

dump() {
  mkdir -p "$BACKUP_DIR"
  chmod 700 "$BACKUP_DIR"
  local name="$PGDATABASE-$(date +%Y%m%d-%H%M%S).dump"
  local tmp="$BACKUP_DIR/.$name.partial"
  # Custom format: compressed, restorable with pg_restore (see docs/deploy.md).
  pg_dump --format=custom --no-owner --file="$tmp"
  mv "$tmp" "$BACKUP_DIR/$name"
  echo "$(date -Is) backup ok: $name ($(du -h "$BACKUP_DIR/$name" | cut -f1))"
  # Keep the newest $BACKUP_KEEP dumps.
  ls -1t "$BACKUP_DIR"/"$PGDATABASE"-*.dump 2>/dev/null | tail -n +"$((BACKUP_KEEP + 1))" | while read -r old; do
    rm -f -- "$old"
    echo "$(date -Is) backup removed: $(basename "$old")"
  done
}

case "${1:-loop}" in
  now)
    dump
    ;;
  loop)
    echo "$(date -Is) backup scheduler: daily at $BACKUP_AT, keeping $BACKUP_KEEP dumps in $BACKUP_DIR"
    # bash is PID 1 here: exit on docker stop instead of waiting for the kill timeout.
    trap 'exit 0' TERM INT
    while true; do
      now=$(date +%s)
      next=$(date -d "today $BACKUP_AT" +%s)
      if [ "$next" -le "$now" ]; then
        next=$(date -d "tomorrow $BACKUP_AT" +%s)
      fi
      sleep $((next - now)) &
      wait $!
      dump || echo "$(date -Is) backup FAILED" >&2
    done
    ;;
  *)
    echo "usage: backup.sh [loop|now]" >&2
    exit 2
    ;;
esac
