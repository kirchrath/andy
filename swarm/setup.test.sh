#!/usr/bin/env bash
# Tests the parts of setup.sh that need no swarm: the names of the created secrets (with a stand-in for docker), and the
# accounts and realm settings against a real Keycloak in Docker (about a minute).
set -euo pipefail

root="$(cd "$(dirname "$0")/.." && pwd)"
cd "$root"
work="$(mktemp -d)"
container="andy-setup-test-$$"
trap 'docker rm -f "$container" > /dev/null 2>&1 || true; rm -rf "$work"' EXIT

check() { if ! eval "$1"; then echo "FAILED: $2" >&2; exit 1; fi; }

# The functions of setup.sh without the part that sets up the stack.
sed -n '/^STACK=/,/^log "Voraussetzungen/p' setup.sh | sed '$d' > "$work/functions.sh"

# Docker reads "${A:-${B}}" in a stack file wrongly and without an error
check '! grep -nE ":-[^}]*[$][{]" swarm/*.yml' "a stack file has a variable inside the default of another one"

# on three nodes the services with data are updated one by one: only the named service is left, the rest of the file stays
rendered=$'version: "3"\nservices:\n  kafka-1:\n    image: a\n  kafka-2:\n    image: b\nnetworks:\n  andy: {}'
check '[[ "$(bash -c "source \"$work/functions.sh\"; only_service kafka-2" <<< "$rendered" | xargs)" == "version: 3 services: kafka-2: image: b networks: andy: {}" ]]' \
  "only_service keeps one service"

# setup.sh creates every secret the stack files need; the certificate of Kafka and the tunnel have their own steps
mkdir "$work/bin"
cat > "$work/bin/docker" <<STUB
#!/usr/bin/env bash
case "\$2" in
  inspect) exit 1 ;;
  create) cat > /dev/null; echo "\$3" >> "$work/created" ;;
esac
STUB
chmod +x "$work/bin/docker"
{
  cat "$work/functions.sh"
  echo 'ANDY_SMTP_HOST='
  sed -n '/^log "Secrets"/,/^log "Versionen"/p' setup.sh | sed '$d'
} > "$work/secrets.sh"
PATH="$work/bin:$PATH" bash -euo pipefail "$work/secrets.sh" > /dev/null
awk '/^secrets:/ {inside = 1; next} /^[^ ]/ {inside = 0} inside && /^  [a-z_]+:$/ {gsub(/[ :]/, ""); print}' swarm/*.yml |
  grep -vE '^(kafka_keystore|kafka_keystore_password|traefik_certificate|traefik_key|cloudflare_tunnel_token)$' | sort -u > "$work/needed"
sort -u "$work/created" > "$work/created.sorted"
check 'diff "$work/needed" "$work/created.sorted"' "secrets of the stack files (<) and of setup.sh (>) differ"

# accounts and realm settings against Keycloak
admin_password=test-admin
docker run -d --name "$container" -p 127.0.0.1::8080 \
  -e KC_BOOTSTRAP_ADMIN_USERNAME=admin -e "KC_BOOTSTRAP_ADMIN_PASSWORD=$admin_password" -e KC_HTTP_RELATIVE_PATH=/auth \
  -v "$root/swarm/keycloak/andy-realm.json:/opt/keycloak/data/import/andy-realm.json:ro" \
  -v "$root/swarm/keycloak/andy-admin-realm.json:/opt/keycloak/data/import/andy-admin-realm.json:ro" \
  "$(sed -n 's/^ *image: \(quay.io\/keycloak.*\)$/\1/p' swarm/infrastructure.yml)" start-dev --import-realm > /dev/null
url="http://$(docker port "$container" 8080/tcp | head -n 1)/auth"
for _ in $(seq 1 90); do
  if curl -sf "$url/realms/andy-admin" > /dev/null; then break; fi
  sleep 1
done

admin_api() {
  local token
  token="$(curl -sf "$url/realms/master/protocol/openid-connect/token" -d client_id=admin-cli -d username=admin \
    -d "password=$admin_password" -d grant_type=password | jq -r .access_token)"
  curl -sf -H "Authorization: Bearer $token" "$url/admin/realms$1" "${@:2}"
}

create_account() {
  bash -euo pipefail -c '
    functions=$1 url=$2 account=("${@:3}")
    set --
    source "$functions"
    KEYCLOAK_LOCAL_URL=$url
    require_interactive() { :; }
    create_keycloak_user "${account[@]}"' _ "$work/functions.sh" "$url" "$admin_password" "$@" > "$work/out.log" 2>&1 || { cat "$work/out.log" >&2; return 1; }
}

# the operator account is created in the realm of the operator and has the role
printf '%s\n' operator1 operator@example.org Olga Operator secret-1 | create_account andy-admin operator
operator_id="$(admin_api '/andy-admin/users?username=operator1&exact=true' | jq -r '.[0].id // empty')"
check '[[ -n "$operator_id" ]]' "operator account in realm andy-admin"
check '[[ "$(admin_api "/andy-admin/users/$operator_id/role-mappings/realm" | jq "any(.[]; .name == \"operator\")")" == true ]]' "role operator"
check '[[ "$(admin_api "/andy/users?username=operator1&exact=true")" == "[]" ]]' "no operator account in realm andy"

# the Andy account is created in realm andy
printf '%s\n' member1 member@example.org Mia Member secret-2 | create_account andy
check '[[ "$(admin_api "/andy/users?username=member1&exact=true" | jq length)" == 1 ]]' "Andy account in realm andy"

# both realms lock accounts after an import, and configure.sh turns the lock on in a realm that was imported without it
lock='[.bruteForceProtected, .permanentLockout, .failureFactor, .waitIncrementSeconds, .maxFailureWaitSeconds, .maxDeltaTimeSeconds] | join(" ")'
expected_lock="true false 10 60 900 43200"
for realm in andy andy-admin; do
  check '[[ "$(admin_api "/$realm" | jq -r "$lock")" == "$expected_lock" ]]' "lock of realm $realm after the import"
  admin_api "/$realm" -X PUT -H 'Content-Type: application/json' -d '{"bruteForceProtected":false,"failureFactor":30}'
done
swarm/keycloak/configure.sh "$url" "$admin_password" admin-secret andy-secret https://admin.andy.example.org/auth andy.example.org > /dev/null
for realm in andy andy-admin; do
  check '[[ "$(admin_api "/$realm" | jq -r "$lock")" == "$expected_lock" ]]' "lock of realm $realm after configure.sh"
done

echo "setup.sh: all checks passed."
