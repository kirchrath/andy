#!/usr/bin/env bash
# Unpacks an archive of backup.sh into a new directory and shows how its parts are put back.
#   restore.sh <andy-....tar.age> <age identity file> <target directory (new or empty)>
# The private key of age (identity file) is not on the server; keep it offline.
set -euo pipefail
umask 077

[[ $# -eq 3 ]] || { echo "usage: $0 <archive.tar.age> <identity file> <target directory>" >&2; exit 1; }
archive="$1" identity="$2" target="$3"
mkdir -p "$target"
[[ -z "$(ls -A "$target")" ]] || { echo "restore: $target is not empty" >&2; exit 1; }

age --decrypt --identity "$identity" "$archive" | tar --extract --directory "$target"
echo "restore: unpacked into $target ($(cd "$target" && ls | xargs))"
cat <<TEXT

Put it back (stack andy stopped except postgres; replace <postgres> by the container of the service andy_postgres):
  docker exec -i <postgres> pg_restore --username postgres --clean --if-exists --dbname andy < $target/andy.dump
  docker exec -i <postgres> pg_restore --username postgres --clean --if-exists --dbname keycloak < $target/keycloak.dump
  docker secret create andy_master_key $target/master-key        (only on a new swarm; the file has no line break)
  step-ca: unpack $target/step-ca.tar into the volume andy_step-ca-data (directory /home/step of the service)
On three nodes: <postgres> is the container of the active database (with-patroni patronictl list shows which one), and
  step-ca.tar is only in the archives of the node where step-ca runs.
Delete $target afterwards, it holds the secrets in plain text.
TEXT
