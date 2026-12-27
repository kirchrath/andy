#!/usr/bin/env bash
# Backs up Andy: the databases andy and keycloak, the master key of andy and the data of step-ca, in one archive encrypted with
# age (only the public key is on the server). The archive is kept in BACKUP_DIR and copied to a second computer (rsync over SSH)
# and to AWS S3. Run by the systemd timer andy-backup.timer on the Docker host; see swarm/AGENTS.md.
#
# Configuration: /etc/andy-backup.env (or the file in ANDY_BACKUP_CONFIG), plain shell variable assignments:
#   AGE_RECIPIENT   public key of age (age1...), required
#   BACKUP_DIR      where the archives stay on this computer (default /var/backups/andy)
#   KEEP_DAYS       how many days archives are kept here and on the second computer (default 14)
#   LOCAL_TARGET    second computer, rsync syntax (user@host:/path/); optional
#   S3_URI          S3 bucket and prefix (s3://bucket/andy); optional, keep the archives there with a lifecycle rule of the bucket
# On three nodes every node makes its own backup, so there is one whichever node fails. The data of step-ca is only in the one of
# the node where step-ca runs.
# At least one of LOCAL_TARGET and S3_URI is required.
set -euo pipefail
umask 077

config="${ANDY_BACKUP_CONFIG:-/etc/andy-backup.env}"
if [[ -f "$config" ]]; then
  # shellcheck disable=SC1090
  source "$config"
fi

STACK="${STACK:-andy}"
BACKUP_DIR="${BACKUP_DIR:-/var/backups/andy}"
KEEP_DAYS="${KEEP_DAYS:-14}"
LOCAL_TARGET="${LOCAL_TARGET:-}"
S3_URI="${S3_URI:-}"

fail() { echo "backup: $*" >&2; exit 1; }

[[ -n "${AGE_RECIPIENT:-}" ]] || fail "AGE_RECIPIENT is not set (public key of age, see swarm/AGENTS.md)"
[[ -n "$LOCAL_TARGET" || -n "$S3_URI" ]] || fail "set LOCAL_TARGET and/or S3_URI, a backup that stays on this computer is no backup"
[[ "$KEEP_DAYS" =~ ^[0-9]+$ ]] || fail "KEEP_DAYS must be a number"

running() { docker ps -q --filter "label=com.docker.swarm.service.name=${STACK}_$1" | head -n 1; }

container_of() {
  local container
  container="$(running "$1")"
  [[ -n "$container" ]] || fail "the service $1 is not running"
  echo "$container"
}

work="$(mktemp -d -p "${BACKUP_TMP:-/dev/shm}" andy-backup.XXXXXX)"
trap 'rm -rf "$work"' EXIT

# On three nodes the service is called postgres-1, -2 or -3 and its database may be a copy, so the dump asks for the active one.
postgres="$(running postgres)"
copy=""
for number in 1 2 3; do
  [[ -n "$postgres" ]] || { postgres="$(running "postgres-$number")" copy=$number; }
done
[[ -n "$postgres" ]] || fail "the service postgres is not running"
echo "backup: databases"
for database in andy keycloak; do
  if [[ -n "$copy" ]]; then
    # shellcheck disable=SC2016
    docker exec "$postgres" bash -c 'PGPASSWORD="$(< /run/secrets/postgres_password)" exec pg_dump --format custom \
      "host=postgres-1,postgres-2,postgres-3 user=postgres target_session_attrs=read-write connect_timeout=5 dbname=$0"' "$database" > "$work/$database.dump"
  else
    docker exec "$postgres" pg_dump --username postgres --format custom "$database" > "$work/$database.dump"
  fi
done

echo "backup: master key"
docker exec "$(container_of andy)" cat /run/secrets/app.crypto.master-key > "$work/master-key"

incomplete=""
if [[ -n "$copy" && "$copy" != 1 ]]; then
  echo "backup: step-ca runs on node 1, its data is in the backup of that node"
elif [[ -z "$(running step-ca)" ]]; then
  # The databases are still backed up, but the run fails so that somebody notices.
  incomplete="step-ca is not running, its data is missing in this backup; older archives are kept"
else
  echo "backup: step-ca"
  docker exec "$(container_of step-ca)" tar --create --directory /home/step . > "$work/step-ca.tar"
  # The answers of setup.sh; they are on this node only and are needed when it is replaced.
  answers="$(dirname "$0")/../../.andy-setup.env"
  [[ ! -f "$answers" ]] || cp "$answers" "$work/andy-setup.env"
fi

mkdir -p "$BACKUP_DIR"
archive="andy-$(date -u +%Y%m%dT%H%M%SZ)${copy:+-node$copy}.tar.age"
tar --create --directory "$work" . | age --recipient "$AGE_RECIPIENT" --output "$BACKUP_DIR/$archive"
echo "backup: $BACKUP_DIR/$archive"

if [[ -n "$LOCAL_TARGET" ]]; then
  echo "backup: second computer"
  rsync -a "$BACKUP_DIR/$archive" "$LOCAL_TARGET"
  host="${LOCAL_TARGET%%:*}"
  directory="${LOCAL_TARGET#*:}"
  [[ -n "$incomplete" ]] || ssh "$host" find "$directory" -maxdepth 1 -name "'andy-*.tar.age'" -mtime "+$KEEP_DAYS" -delete
fi

if [[ -n "$S3_URI" ]]; then
  echo "backup: S3"
  aws s3 cp "$BACKUP_DIR/$archive" "${S3_URI%/}/$archive" --only-show-errors
fi

[[ -z "$incomplete" ]] || fail "$incomplete"
find "$BACKUP_DIR" -maxdepth 1 -name 'andy-*.tar.age' -mtime "+$KEEP_DAYS" -delete
echo "backup: done"
