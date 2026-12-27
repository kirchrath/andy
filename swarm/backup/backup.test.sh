#!/usr/bin/env bash
# Tests backup.sh and restore.sh with real age and stand-ins for docker, rsync, ssh and aws (no stack needed).
set -euo pipefail

here="$(cd "$(dirname "$0")" && pwd)"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
mkdir "$work/bin" "$work/backups" "$work/tmp"
calls="$work/calls.log"
: > "$calls"

cat > "$work/bin/docker" <<STUB
#!/usr/bin/env bash
echo "docker \$*" >> "$calls"
case "\$1" in
  ps)
    # On three nodes this one is node 2: a copy of the database, no step-ca
    [[ -n "\${THREE_NODES:-}" ]] && case "\${4##*_}" in postgres | postgres-1 | step-ca) exit ;; esac
    [[ -n "\${NODE_1_WITHOUT_CA:-}" ]] && case "\${4##*_}" in postgres | step-ca) exit ;; esac
    echo "container-\${4##*_}" ;;
  exec)
    case "\$*" in
      *pg_dump*) echo "dump of \${@: -1}" ;;
      *master-key*) printf 'master-key-value' ;;
      *tar*) echo "step-ca data" ;;
    esac ;;
esac
STUB
for tool in rsync ssh aws; do
  printf '#!/usr/bin/env bash\necho "%s $*" >> "%s"\n' "$tool" "$calls" > "$work/bin/$tool"
done
chmod +x "$work/bin/"*

age-keygen -o "$work/identity.txt" 2> /dev/null
recipient="$(age-keygen -y "$work/identity.txt")"

check() { if ! eval "$1"; then echo "FAILED: $2" >&2; exit 1; fi; }

run_backup() {
  env PATH="$work/bin:$PATH" ANDY_BACKUP_CONFIG=/nonexistent BACKUP_TMP="$work/tmp" BACKUP_DIR="$work/backups" \
    AGE_RECIPIENT="$recipient" KEEP_DAYS=14 "$@" "$here/backup.sh" > "$work/out.log" 2>&1
}

# a backup without any target is refused
check '! run_backup' "no target must fail"
check 'grep -q "LOCAL_TARGET and/or S3_URI" "$work/out.log"' "message for no target"

# a complete backup
run_backup LOCAL_TARGET=user@nas:/srv/andy/ S3_URI=s3://bucket/andy/
archive="$(ls "$work/backups"/andy-*.tar.age)"
check '[[ -n "$archive" ]]' "archive exists"
check 'grep -q "^rsync -a $archive user@nas:/srv/andy/$" "$calls"' "rsync call"
check 'grep -q "^ssh user@nas find /srv/andy/ .*-mtime +14 -delete" "$calls"' "pruning of the second computer"
check 'grep -q "^aws s3 cp $archive s3://bucket/andy/andy-.*.tar.age" "$calls"' "S3 call"
check '[[ -z "$(ls -A "$work/tmp")" ]]' "temporary files removed"
check '! grep -q "master-key-value" "$archive"' "archive is encrypted"

# restore
"$here/restore.sh" "$archive" "$work/identity.txt" "$work/restored" > /dev/null
check '[[ "$(cat "$work/restored/master-key")" == "master-key-value" ]]' "master key restored"
check 'grep -q "dump of andy" "$work/restored/andy.dump"' "andy dump restored"
check 'grep -q "dump of keycloak" "$work/restored/keycloak.dump"' "keycloak dump restored"
check 'grep -q "step-ca data" "$work/restored/step-ca.tar"' "step-ca restored"
check '! "$here/restore.sh" "$archive" "$work/identity.txt" "$work/restored" 2> /dev/null' "restore into a non-empty directory must fail"

# on three nodes: from the active database, without step-ca if it runs elsewhere
: > "$calls"
run_backup S3_URI=s3://bucket/andy THREE_NODES=1
archive="$(ls "$work/backups"/andy-*-node2.tar.age)"
check 'grep -q "docker exec container-postgres-2 .*" "$calls" && grep -q "target_session_attrs=read-write" "$calls"' "dump of the active database"
"$here/restore.sh" "$archive" "$work/identity.txt" "$work/restored-node2" > /dev/null
check '[[ -s "$work/restored-node2/keycloak.dump" && ! -e "$work/restored-node2/step-ca.tar" ]]' "archive of node 2"

# the answers of setup.sh belong to the backup of the node with step-ca; a copy of the scripts, so that no real file is touched
mkdir -p "$work/repository/swarm/backup"
cp "$here/backup.sh" "$work/repository/swarm/backup/"
echo "ANDY_NODES=3" > "$work/repository/.andy-setup.env"
rm "$work/backups"/andy-*.tar.age
here="$work/repository/swarm/backup" run_backup S3_URI=s3://bucket/andy
"$here/restore.sh" "$work/backups"/andy-*.tar.age "$work/identity.txt" "$work/restored-answers" > /dev/null
check '[[ "$(cat "$work/restored-answers/andy-setup.env")" == "ANDY_NODES=3" ]]' "answers of setup.sh restored"

# node 1 without a running step-ca: the databases are backed up, but the run fails and old archives with the CA stay
touch -d "30 days ago" "$work/backups/andy-with-ca.tar.age"
: > "$calls"
check '! run_backup LOCAL_TARGET=user@nas:/srv/andy/ NODE_1_WITHOUT_CA=1' "a backup without the CA must fail"
check 'grep -q "step-ca is not running" "$work/out.log"' "message for the missing CA"
check 'ls "$work/backups"/andy-*-node1.tar.age > /dev/null && grep -q "^rsync" "$calls"' "databases are backed up without the CA"
check '[[ -e "$work/backups/andy-with-ca.tar.age" ]] && ! grep -q "^ssh" "$calls"' "archives with the CA are kept"
rm "$work/backups/andy-with-ca.tar.age"

# old archives are removed
touch -d "30 days ago" "$work/backups/andy-old.tar.age"
run_backup S3_URI=s3://bucket/andy
check '[[ ! -e "$work/backups/andy-old.tar.age" ]]' "old archive removed"

echo "backup tests passed"
