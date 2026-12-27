#!/usr/bin/env bash
# Sets up Andy in the Docker Swarm of this machine, for the first start and for every later one (idempotent).
#
#   ./setup.sh                  set up or update the stack; asks only for what is missing
#   ./setup.sh --reconfigure    ask for all settings again (host), current values as default
#   ./setup.sh --no-build       do not build the images (they have to exist in the versions of the pom.xml files)
#
# It runs Andy on one node or on three (one may fail). Three nodes need images from a registry, and the script always runs
# on the same node, the one with the label andy.node=1 (see swarm/AGENTS.md).
#
# What it does: initializes the swarm, creates all secrets (generated passwords are shown once at the end), builds the
# images, deploys the stack in the right order (step-ca first,
# then the Kafka certificate, then everything), brings the Keycloak realms up to date (swarm/keycloak/configure.sh),
# exports the root certificate of step-ca and offers to create the Andy account and the operator account in Keycloak.
# Non-secret answers are kept in .andy-setup.env (not checked in), secrets only in Docker.
set -euo pipefail

cd "$(dirname "$0")"

STACK=andy
CONFIG_FILE=.andy-setup.env
ROOT_CERT_FILE=andy-root-ca.crt
DOMAIN=andy.internal
KEYCLOAK_LOCAL_URL=http://localhost:7080/auth
KEYCLOAK_REALM=andy
KEYCLOAK_OPERATOR_REALM=andy-admin
KEYCLOAK_OPERATOR_ROLE=operator
KAFKA_SERVICES=(andy andy-admin)
STACK_FILES=(step-ca infrastructure postgres kafka kafka-init andy frontend andy-admin admin-frontend)
CLUSTER_STACK_FILES=(step-ca infrastructure infrastructure-cluster postgres-cluster kafka-cluster kafka-init andy frontend andy-admin admin-frontend)
BACKENDS=(andy andy-admin)
READY_TIMEOUT_SECONDS=600

# shellcheck source=swarm/cluster.sh
source swarm/cluster.sh

reconfigure=false
build=true
for argument in "$@"; do
  case "$argument" in
    --reconfigure) reconfigure=true ;;
    --no-build) build=false ;;
    -h | --help)
      sed -n '2,16p' "$0" | sed 's/^# \{0,1\}//'
      exit 0
      ;;
    *)
      echo "Unknown option: $argument (see --help)" >&2
      exit 1
      ;;
  esac
done

generated_secrets=()   # "name|value" of secrets created in this run that the user may need

log() { printf '\n==> %s\n' "$*"; }
fail() { echo "Error: $*" >&2; exit 1; }

require() {
  command -v "$1" > /dev/null 2>&1 || fail "'$1' is needed but not installed."
}

# Escapes a value for a double-quoted JSON or YAML string.
json_escape() { printf '%s' "$1" | sed 's/\\/\\\\/g; s/"/\\"/g'; }

secret_exists() { docker secret inspect "$1" > /dev/null 2>&1; }

# Highest version n of the secrets <prefix>_v<n>, 0 if there is none.
latest_secret_version() {
  local latest
  latest="$(docker secret ls --format '{{.Name}}' | sed -n "s/^${1}_v\([0-9][0-9]*\)\$/\1/p" | sort -n | tail -n 1)"
  echo "${latest:-0}"
}

# Highest version n for which all of the secrets <prefix>_v<n> exist, 0 if there is none.
complete_secret_version() {
  local version prefix
  for ((version = $(latest_secret_version "$1"); version > 0; version--)); do
    for prefix in "$@"; do secret_exists "${prefix}_v$version" || continue 2; done
    break
  done
  echo "$version"
}

# A version that no part of a certificate has yet, also not one of a run that was interrupted.
next_certificate_version() {
  local prefix version highest=0
  for prefix in "$@"; do
    version="$({ docker secret ls --format '{{.Name}}'; docker config ls --format '{{.Name}}'; } | sed -n "s/^${prefix}_v\([0-9][0-9]*\)\$/\1/p" | sort -n | tail -n 1)"
    [[ "${version:-0}" -le "$highest" ]] || highest=$version
  done
  echo $((highest + 1))
}

random_password() { openssl rand -base64 24 | tr -d '\n/+=' | cut -c1-32; }

# Creates a secret with a generated password unless it exists; remember it if the user needs to know it.
generate_secret() {
  local name=$1 show=${2:-false} value
  secret_exists "$name" && return 0
  value="$(random_password)"
  printf '%s' "$value" | docker secret create "$name" - > /dev/null
  echo "  created secret $name"
  if [[ "$show" == true ]]; then
    generated_secrets+=("$name|$value")
  fi
}

require_interactive() {
  [[ -t 0 ]] || fail "'$1' is missing and cannot be asked for without a terminal; run ./setup.sh interactively once."
}

# ask VARIABLE "question" [default] – keeps a value that is set already unless --reconfigure is given.
ask() {
  local variable=$1 question=$2 default=${3:-} current answer
  current="${!variable:-$default}"
  if [[ -n "${!variable:-}" && "$reconfigure" == false ]]; then
    return 0
  fi
  if [[ ! -t 0 && -n "$default" ]]; then
    printf -v "$variable" '%s' "$default"
    return 0
  fi
  require_interactive "$variable"
  read -r -p "$question${current:+ [$current]}: " answer
  printf -v "$variable" '%s' "${answer:-$current}"
}

ask_secret() {
  local question=$1 answer
  require_interactive "$question"
  read -r -s -p "$question: " answer
  echo >&2
  printf '%s' "$answer"
}

ask_yes_no() {
  local question=$1 default=$2 answer
  [[ -t 0 ]] || { [[ "$default" == y ]]; return; }
  read -r -p "$question [$([[ $default == y ]] && echo J/n || echo j/N)]: " answer
  answer="${answer:-$default}"
  [[ "$answer" =~ ^[jJyY] ]]
}

save_config() {
  {
    echo "# Answers of setup.sh (no secrets). Delete lines or run ./setup.sh --reconfigure to change them."
    for variable in ANDY_NODES ANDY_TRAEFIK_CERT_FOR ANDY_DOMAIN ANDY_SMTP_HOST ANDY_SMTP_PORT ANDY_SMTP_FROM ANDY_SMTP_USER ANDY_REGISTRY ANDY_RELEASE ANDY_KAFKA_HOST ANDY_KAFKA_CERT_CA; do
      printf '%s=%q\n' "$variable" "${!variable:-}"
    done
  } > "$CONFIG_FILE"
}

# Project version of a pom.xml: the first <version> after the parent block.
pom_version() {
  awk '/<\/parent>/ {parent_done = 1} parent_done && /<version>/ {gsub(/.*<version>|<\/version>.*/, ""); print; exit}' "$1/pom.xml"
}

all_services_ready() {
  # Ready if all services show n/n replicas; kafka-init ends by itself and counts as ready.
  local not_ready
  not_ready="$(docker stack services "$STACK" --format '{{.Name}} {{.Replicas}}' |
    awk '$1 !~ /kafka-init$/ { split($2, r, "/"); if (r[1] != r[2] || r[2] == 0) print $1 }')"
  [[ -z "$not_ready" ]]
}

wait_until() {
  local description=$1 check=$2 waited=0
  until eval "$check"; do
    [[ "$waited" -lt "$READY_TIMEOUT_SECONDS" ]] || fail "Timeout while waiting for $description."
    sleep 5
    waited=$((waited + 5))
  done
}

# Traefik finds a new container some seconds after Swarm calls it ready.
sign_in_reachable() {
  curl -sk --max-time 5 --noproxy '*' --resolve "$DOMAIN:443:127.0.0.1" "https://$DOMAIN/auth/realms/$KEYCLOAK_REALM/.well-known/openid-configuration" 2> /dev/null |
    jq -e .issuer > /dev/null 2>&1
}

# Docker does not change a config, so the files of the stack carry their content in the name of the config.
name_configs() {
  local file name path
  while read -r name path; do
    export "ANDY_CONFIG_$(tr '[:lower:]' '[:upper:]' <<< "$name")=$(openssl dgst -sha256 -r "swarm/$path" | cut -c1-12)"
  done < <(for file in swarm/*.yml; do
    awk '/^  [a-z_]+:$/ { gsub(/[ :]/, ""); name = $0 } /^    file: / { sub(/^\.\//, "", $2); print name, $2 }' "$file"
  done)
}

step_ca_healthy() { [[ -n "$(docker ps --filter "name=${STACK}_step-ca" --filter health=healthy --quiet)" ]]; }

deploy() {
  local args=() file
  for file in "$@"; do args+=(-c "swarm/${file}.yml"); done
  [[ "$ANDY_NODES" == 1 ]] || args+=(-c swarm/network-cluster.yml)
  # --prune removes services that are not in the files any more (the services of Version 0).
  docker stack deploy --with-registry-auth --prune "${args[@]}" "$STACK"
}

# The variants keep their data in different volumes, so after a change Andy would start with empty databases.
refuse_other_variant() {
  local service=postgres volume=postgres-data
  [[ "$ANDY_NODES" == 3 ]] || { service=postgres-1 volume=postgres-cluster-data; }
  if docker service inspect "${STACK}_$service" > /dev/null 2>&1 || docker volume inspect "${STACK}_$volume" > /dev/null 2>&1; then
    fail "This installation has its data in the other variant (service or volume ${STACK}_$service). Changing the number of nodes
would start Andy with empty databases, setup.sh does not move the data. Nothing was changed."
  fi
}

# Three nodes: checks that all are managers and gives them the numbers that bind the services with data to their node.
prepare_nodes() {
  local own ready numbers node number=2
  own="$(docker info --format '{{.Swarm.NodeID}}')"
  ready="$(docker node ls --format '{{.Status}} {{.ManagerStatus}}' | grep -cE '^Ready (Leader|Reachable)$' || true)"
  [[ "$ready" -eq 3 && "$(docker node ls --quiet | wc -l)" -eq 3 ]] || fail "Three nodes are needed, all managers and ready \
(now: $ready). Join the others with the command that 'docker swarm join-token manager' shows here."
  numbers="$(node_numbers)"
  if [[ -z "$numbers" ]]; then
    docker node update --label-add andy.node=1 "$own" > /dev/null
    for node in $(docker node ls --quiet); do
      [[ "$node" == "${own}"* || "$own" == "${node}"* ]] && continue
      docker node update --label-add "andy.node=$number" "$node" > /dev/null
      number=$((number + 1))
    done
    numbers="$(node_numbers)"
  fi
  [[ "$numbers" == "1 2 3" ]] || fail "The nodes need the labels andy.node=1, 2 and 3 (now: ${numbers:-none})."
  [[ "$(docker node inspect self --format '{{index .Spec.Labels "andy.node"}}')" == 1 ]] || fail "Run setup.sh on the node with the label andy.node=1."
}

# "docker stack deploy" restarts all changed services at the same time. That would stop all copies of the data at once, so on
# three nodes the services with data are updated one after the other, each once the others have caught up.
update_data_services() {
  local args=() file kind number service configuration together
  for file in "${CLUSTER_STACK_FILES[@]}" network-cluster; do args+=(-c "swarm/${file}.yml"); done
  configuration="$(docker stack config "${args[@]}")"
  for kind in etcd postgres kafka; do
    together=false
    if [[ "$kind" == kafka ]] && kafka_ca_changed; then
      together=true
      echo "  step-ca hat eine andere CA: Kafka wird als Ganzes aktualisiert und steht dabei kurz still"
    fi
    for number in 1 2 3; do
      service="$kind-$number"
      [[ -n "$(docker service ls --quiet --filter "name=${STACK}_$service")" ]] || continue
      [[ "$together" == true ]] || wait_until "all copies of $kind" "${kind}_complete"
      echo "  $service"
      only_service "$service" <<< "$configuration" |
        docker stack deploy --with-registry-auth --detach="$together" -c - "$STACK" > /dev/null
    done
    [[ -z "$(docker service ls --quiet --filter "name=${STACK}_$kind-1")" ]] || wait_until "all copies of $kind" "${kind}_complete"
  done
}

# After a change of the CA the brokers reject each other until all have the new certificates, so they cannot be updated one by one.
kafka_ca_changed() {
  local number running
  for number in 1 2 3; do
    running="$(docker service inspect "${STACK}_kafka-$number" --format '{{range .Spec.TaskTemplate.ContainerSpec.Configs}}{{println .ConfigName}}{{end}}' 2> /dev/null |
      sed -n '/^andy_root_ca_v/p')"
    [[ -z "$running" ]] || [[ "$(root_ca "$running")" == "$(root_ca "andy_root_ca_v$ANDY_KAFKA_CERT_VERSION")" ]] || return 0
  done
  return 1
}

root_ca() { docker config inspect "$1" --format '{{json .Spec.Data}}'; }

# Keeps one service of the output of "docker stack config" and everything outside of "services".
only_service() {
  awk -v service="$1" '
    /^[^ ]/ { in_services = ($0 == "services:"); keep = 1 }
    in_services && /^  [^ ]/ { keep = ($0 == "  " service ":") }
    keep || !in_services'
}

# Images keep their tag (the version of the pom.xml) when they are built again, and Swarm does not restart a service
# whose tag did not change. So every service whose running container uses an older image than the one the tag points
# to now is restarted. Works for the containers of this node, which is all of them on a single-node swarm.
restart_outdated_services() {
  local service image newest container outdated
  for service in $(docker stack services "$STACK" --format '{{.Name}}'); do
    image="$(docker service inspect "$service" --format '{{.Spec.TaskTemplate.ContainerSpec.Image}}')"
    image="${image%%@*}"
    newest="$(docker image inspect "$image" --format '{{.Id}}' 2> /dev/null)" || continue
    outdated=false
    for container in $(docker ps -q --filter "label=com.docker.swarm.service.name=$service"); do
      [[ "$(docker inspect "$container" --format '{{.Image}}')" == "$newest" ]] || outdated=true
    done
    if [[ "$outdated" == true ]]; then
      echo "  $service läuft mit einem älteren Image und wird neu gestartet"
      docker service update --force --quiet "$service" > /dev/null
    fi
  done
}

# Reads a Docker secret from the running container of a service of the stack (Docker shows no secret values).
secret_of_service() {
  local service=$1 file=$2 container
  container="$(docker ps -q --filter "label=com.docker.swarm.service.name=${STACK}_${service}" | head -n 1)"
  [[ -n "$container" ]] || fail "The service $service is not running."
  docker exec "$container" cat "/run/secrets/$file"
}

keycloak_admin_password() { secret_of_service keycloak keycloak_admin_password; }

# create_keycloak_user <admin password> <realm> [realm role] – the role is also assigned to an account that exists.
create_keycloak_user() {
  local admin_password=$1 realm=$2 role=${3:-} username email first_name last_name password token existing user_id users_url user_query
  echo "Konto in Keycloak (Realm '$realm'${role:+, Rolle '$role'}):"
  read -r -p "  Benutzername: " username
  read -r -p "  E-Mail: " email
  read -r -p "  Vorname (erscheint im Benutzermenü): " first_name
  read -r -p "  Nachname: " last_name
  password="$(ask_secret "  Passwort")"
  [[ -n "$username" && -n "$password" ]] || fail "Username and password must not be empty."

  wait_until "Keycloak" "curl -sf '$KEYCLOAK_LOCAL_URL/realms/$realm' > /dev/null"
  token="$(curl -sf "$KEYCLOAK_LOCAL_URL/realms/master/protocol/openid-connect/token" \
    --data-urlencode client_id=admin-cli --data-urlencode username=admin \
    --data-urlencode "password=$admin_password" --data-urlencode grant_type=password |
    sed -n 's/.*"access_token":"\([^"]*\)".*/\1/p')" || true
  [[ -n "$token" ]] || fail "Could not sign in to Keycloak as admin (wrong password?)."

  users_url="$KEYCLOAK_LOCAL_URL/admin/realms/$realm/users"
  user_query="$users_url?username=$(jq -rn --arg name "$username" '$name | @uri')&exact=true"
  existing="$(curl -sf -H "Authorization: Bearer $token" "$user_query")"
  if [[ "$existing" != "[]" ]]; then
    echo "  Den Benutzer '$username' gibt es schon; Angaben und Passwort bleiben unverändert."
  elif ! curl -sf -X POST -H "Authorization: Bearer $token" -H 'Content-Type: application/json' \
    "$users_url" \
    -d "{\"username\":\"$(json_escape "$username")\",\"email\":\"$(json_escape "$email")\",\"firstName\":\"$(json_escape "$first_name")\",\"lastName\":\"$(json_escape "$last_name")\",\"enabled\":true,\"emailVerified\":true,\"credentials\":[{\"type\":\"password\",\"value\":\"$(json_escape "$password")\",\"temporary\":false}]}"; then
    fail "Creating the Keycloak user failed."
  else
    echo "  Benutzer '$username' angelegt."
  fi
  # Also for an existing account: an earlier run may have ended before this step.
  if [[ -n "$role" ]]; then
    user_id="$(curl -sf -H "Authorization: Bearer $token" "$user_query" | jq -r '.[0].id')"
    curl -sf -H "Authorization: Bearer $token" "$KEYCLOAK_LOCAL_URL/admin/realms/$realm/roles/$role" | jq -c '[.]' |
      curl -sf -X POST -H "Authorization: Bearer $token" -H 'Content-Type: application/json' \
        "$users_url/$user_id/role-mappings/realm" --data-binary @- ||
      fail "Assigning the role '$role' failed."
    echo "  Rolle '$role' zugewiesen."
  fi
}

# ---------------------------------------------------------------------------------------------------------------------

log "Voraussetzungen prüfen"
for command in docker openssl curl awk sed jq; do require "$command"; done
docker info > /dev/null 2>&1 || fail "Docker is not running."
if [[ "$(docker info --format '{{.Swarm.LocalNodeState}}')" != active ]]; then
  echo "  Swarm wird initialisiert ..."
  docker swarm init > /dev/null
fi

log "Konfiguration"
[[ -f "$CONFIG_FILE" ]] && source "$CONFIG_FILE"
ask ANDY_DOMAIN "Domain von Andy (der Betreiber läuft unter admin.<Domain>)" "$DOMAIN"
DOMAIN=$ANDY_DOMAIN
ask ANDY_NODES "Anzahl der Knoten (1 oder 3; mit 3 darf einer ausfallen)" 1
[[ "$ANDY_NODES" == 1 || "$ANDY_NODES" == 3 ]] || fail "Andy runs on 1 or 3 nodes."
refuse_other_variant
ANDY_REGISTRY="${ANDY_REGISTRY:-}"
[[ ! -t 0 ]] || ask ANDY_REGISTRY "Registry der Images, z. B. ghcr.io/<besitzer>/ (Eingabetaste: lokal gebaute Images)" ""
if [[ -n "$ANDY_REGISTRY" ]]; then
  [[ "$ANDY_REGISTRY" == */ ]] || fail "ANDY_REGISTRY has to end with a slash."
  ask ANDY_RELEASE "Version der Release-Images (Tag ohne v)" ""
  build=false
fi
[[ "$ANDY_NODES" == 1 || -n "$ANDY_REGISTRY" ]] || fail "Three nodes need the images from a registry, set ANDY_REGISTRY."
ANDY_SMTP_HOST="${ANDY_SMTP_HOST:-}"
if [[ -t 0 ]]; then
  ask ANDY_SMTP_HOST "SMTP-Server für die E-Mails von Keycloak (Einladung, Passwort setzen; Eingabetaste: keiner)" ""
fi
if [[ -n "$ANDY_SMTP_HOST" ]]; then
  ask ANDY_SMTP_PORT "SMTP-Port (STARTTLS)" "587"
  ask ANDY_SMTP_FROM "Absenderadresse (bei dem Dienst verifiziert)" ""
  ask ANDY_SMTP_USER "SMTP-Benutzer" ""
fi
[[ "$ANDY_NODES" == 3 ]] || ask ANDY_KAFKA_HOST "Adresse, die Kafka externen Clients mitteilt" "$DOMAIN:7094"
save_config
echo "  gespeichert in $CONFIG_FILE"

databases=postgres
if [[ "$ANDY_NODES" == 3 ]]; then
  log "Drei Knoten prüfen"
  prepare_nodes
  docker node ls --format '  {{.Hostname}}: {{.Status}}, {{.ManagerStatus}}'
  STACK_FILES=("${CLUSTER_STACK_FILES[@]}")
  databases=postgres-cluster
  export ANDY_REPLICAS=3
  export ANDY_DB_HOSTS=postgres-1:5432,postgres-2:5432,postgres-3:5432
  export ANDY_KAFKA_BOOTSTRAP=kafka-1:9094,kafka-2:9094,kafka-3:9094
  export ANDY_POSTGRES_VERSION="$ANDY_RELEASE"
fi

log "Secrets"
generate_secret step_ca_password true
generate_secret postgres_password
# Only used on three nodes (swarm/postgres-cluster.yml).
generate_secret postgres_replication_password
generate_secret keycloak_db_password
# The SMTP password of Keycloak; the secret has to exist for the stack, so without an SMTP server it holds a placeholder.
# To change it: remove the stack service keycloak, run "docker secret rm smtp_password" and ./setup.sh again.
if ! secret_exists smtp_password; then
  if [[ -n "$ANDY_SMTP_HOST" ]]; then
    printf '%s' "$(ask_secret "SMTP-Passwort")" | docker secret create smtp_password - > /dev/null
  else
    printf 'unused' | docker secret create smtp_password - > /dev/null
  fi
  echo "  created secret smtp_password"
fi
generate_secret andy_db_password
generate_secret keycloak_admin_password true
generate_secret kafka_admin_password
for service in "${KAFKA_SERVICES[@]}"; do generate_secret "kafka_${service//-/_}_password"; done
# Set in Keycloak as the secret of the service account clients andy-admin and andy (swarm/keycloak/configure.sh).
generate_secret keycloak_andy_admin_client_secret
generate_secret keycloak_andy_client_secret
generate_secret andy_oauth_state_secret
# The master key wraps the data keys of all tenants: without it their credentials cannot be read any more. It is shown once.
if ! secret_exists andy_master_key; then
  master_key="$(openssl rand -base64 32)"
  printf '%s' "$master_key" | docker secret create andy_master_key - > /dev/null
  echo "  created secret andy_master_key"
  generated_secrets+=("andy_master_key|$master_key")
fi

log "Versionen"
for backend in "${BACKENDS[@]}"; do
  # andy gives ANDY_VERSION, andy-admin ANDY_ADMIN_VERSION
  variable="ANDY_$(echo "${backend#andy}" | sed 's/^-//' | tr '[:lower:]' '[:upper:]')"
  variable="${variable%_}_VERSION"
  export "$variable=$(pom_version "$backend")"
  echo "  $variable=${!variable}"
done
ANDY_FRONTEND_VERSION="$(sed -n 's/^  "version": "\(.*\)",$/\1/p' frontend/package.json | head -n 1)"
export ANDY_FRONTEND_VERSION
echo "  ANDY_FRONTEND_VERSION=$ANDY_FRONTEND_VERSION"
ANDY_ADMIN_FRONTEND_VERSION="$(sed -n 's/^  "version": "\(.*\)",$/\1/p' admin-frontend/package.json | head -n 1)"
export ANDY_ADMIN_FRONTEND_VERSION
echo "  ANDY_ADMIN_FRONTEND_VERSION=$ANDY_ADMIN_FRONTEND_VERSION"
if [[ -n "$ANDY_REGISTRY" ]]; then
  # The release images carry the tag of the release, not the versions of the project files.
  ANDY_VERSION=$ANDY_RELEASE ANDY_ADMIN_VERSION=$ANDY_RELEASE
  ANDY_FRONTEND_VERSION=$ANDY_RELEASE ANDY_ADMIN_FRONTEND_VERSION=$ANDY_RELEASE
  export ANDY_VERSION ANDY_ADMIN_VERSION ANDY_FRONTEND_VERSION ANDY_ADMIN_FRONTEND_VERSION
  echo "  Release-Images $ANDY_REGISTRY...:$ANDY_RELEASE"
fi
export ANDY_DOMAIN ANDY_REGISTRY ANDY_KAFKA_HOST ANDY_SMTP_HOST ANDY_SMTP_PORT ANDY_SMTP_FROM ANDY_SMTP_USER
unset ANDY_KEYCLOAK_URL
name_configs

if [[ "$build" == true ]]; then
  log "Images bauen (./build.sh --skip-tests)"
  ./build.sh --skip-tests
fi

first_start=false
if ! docker service inspect "${STACK}_step-ca" > /dev/null 2>&1; then
  first_start=true
  log "Erster Start: step-ca und Datenbank deployen"
  # Everything else needs a certificate of step-ca, which can only be created once step-ca runs.
  deploy step-ca "$databases"
fi
# Also later: after a restart of the server it may not run yet.
wait_until "step-ca" step_ca_healthy

log "Kafka-Zertifikat"
# Kafka checks its own certificate against the root certificate of step-ca at startup. Docker secrets survive a removed
# stack, the CA does not if its volume was removed; the fingerprint of the CA the certificate was issued by is therefore
# remembered, and a new certificate is created when the CA is another one.
ca_fingerprint="$(docker exec "$(docker ps -q -f "name=${STACK}_step-ca" | head -n 1)" cat /home/step/certs/root_ca.crt |
  openssl x509 -noout -fingerprint -sha256)"
cert_version="$(complete_secret_version kafka_keystore kafka_keystore_password)"
next_version="$(next_certificate_version kafka_keystore kafka_keystore_password andy_root_ca)"
if [[ "$cert_version" -eq 0 ]]; then
  cert_version=$next_version
  swarm/kafka/create-certificate.sh "$cert_version"
elif [[ "${ANDY_KAFKA_CERT_CA:-}" == "$ca_fingerprint" ]]; then
  echo "  vorhanden (Version $cert_version); jährlich erneuern: swarm/kafka/create-certificate.sh $next_version und ./setup.sh"
elif [[ -n "${ANDY_KAFKA_CERT_CA:-}" ]] ||
  ask_yes_no "Zertifikat Version $cert_version: Ob es zur aktuellen CA von step-ca passt, ist unbekannt. Neue Version erzeugen?" y; then
  [[ -z "${ANDY_KAFKA_CERT_CA:-}" ]] || echo "  step-ca hat eine andere CA als beim letzten Mal; das Kafka-Zertifikat wird neu ausgestellt."
  cert_version=$next_version
  swarm/kafka/create-certificate.sh "$cert_version"
fi
ANDY_KAFKA_CERT_CA="$ca_fingerprint"
save_config
export ANDY_KAFKA_CERT_VERSION="$cert_version"
# Certificates from before the root certificate was a Docker config.
if ! docker config inspect "andy_root_ca_v$cert_version" > /dev/null 2>&1; then
  docker exec "$(docker ps -q -f "name=${STACK}_step-ca" | head -n 1)" cat /home/step/certs/root_ca.crt |
    docker config create "andy_root_ca_v$cert_version" - > /dev/null
fi

if [[ "$ANDY_NODES" == 3 ]]; then
  log "Zertifikat von Traefik"
  ANDY_TRAEFIK_CERT_VERSION="$(complete_secret_version traefik_certificate traefik_key)"
  next_version="$(next_certificate_version traefik_certificate traefik_key)"
  if [[ "$ANDY_TRAEFIK_CERT_VERSION" -eq 0 || "${ANDY_TRAEFIK_CERT_FOR:-}" != "$DOMAIN $ca_fingerprint" ]]; then
    ANDY_TRAEFIK_CERT_VERSION=$next_version
    swarm/traefik/create-certificate.sh "$ANDY_TRAEFIK_CERT_VERSION" "$DOMAIN"
    ANDY_TRAEFIK_CERT_FOR="$DOMAIN $ca_fingerprint"
    save_config
  else
    echo "  vorhanden (Version $ANDY_TRAEFIK_CERT_VERSION); jährlich erneuern: swarm/traefik/create-certificate.sh $next_version $DOMAIN und ./setup.sh"
  fi
  export ANDY_TRAEFIK_CERT_VERSION
  if [[ "$first_start" == false ]]; then
    log "Datendienste nacheinander aktualisieren"
    update_data_services
  fi
fi

log "Gesamten Stack deployen"
if secret_exists cloudflare_tunnel_token; then STACK_FILES+=(tunnel); fi
deploy "${STACK_FILES[@]}"
log "Auf die Services warten (bis zu $((READY_TIMEOUT_SECONDS / 60)) Minuten)"
wait_until "all services" all_services_ready
if [[ "$build" == true ]]; then
  log "Services mit neu gebauten Images neu starten"
  restart_outdated_services
  wait_until "all services" all_services_ready
fi
wait_until "the sign-in" sign_in_reachable
docker stack services "$STACK" --format 'table {{.Name}}\t{{.Replicas}}\t{{.Image}}'

log "Keycloak-Realms aktualisieren"
# Keycloak imports a realm file only once; configure.sh adds what came later and sets the client secret of andy-admin.
wait_until "Keycloak" "curl -sf '$KEYCLOAK_LOCAL_URL/realms/$KEYCLOAK_OPERATOR_REALM' > /dev/null"
ANDY_SMTP_PASSWORD="$(secret_of_service keycloak smtp_password)" swarm/keycloak/configure.sh "$KEYCLOAK_LOCAL_URL" "$(keycloak_admin_password)" \
  "$(secret_of_service andy-admin app.keycloak.client-secret)" "$(secret_of_service andy app.keycloak.client-secret)" \
  "https://admin.$DOMAIN/auth" "$DOMAIN"

log "Root-Zertifikat von step-ca"
docker exec "$(docker ps -q -f "name=${STACK}_step-ca" | head -n 1)" cat /home/step/certs/root_ca.crt > "$ROOT_CERT_FILE"
openssl x509 -in "$ROOT_CERT_FILE" -noout -subject -enddate -fingerprint -sha256

log "Konten"
if [[ "$first_start" == true ]]; then default_create=y; else default_create=n; fi
if ask_yes_no "Andy-Konto in Keycloak anlegen?" "$default_create"; then
  create_keycloak_user "$(keycloak_admin_password)" "$KEYCLOAK_REALM"
fi
if ask_yes_no "Betreiber-Konto (Verwaltung der Mandanten unter https://admin.$DOMAIN/) anlegen?" "$default_create"; then
  create_keycloak_user "$(keycloak_admin_password)" "$KEYCLOAK_OPERATOR_REALM" "$KEYCLOAK_OPERATOR_ROLE"
fi

log "Zusammenfassung"
# Neither command exists everywhere (macOS has no "hostname -I"); a failure here must not end the script (set -e).
server_ip="$( (hostname -I 2> /dev/null || ipconfig getifaddr en0 2> /dev/null || true) | awk '{print $1}')"
echo "  Andy:            https://$DOMAIN/"
echo "  Betreiber:       https://admin.$DOMAIN/"
echo "  Keycloak-Admin:  https://$DOMAIN/auth/admin  (Benutzer: admin)"
echo "  Root-Zertifikat: $ROOT_CERT_FILE (auf jedem Gerät installieren)"
[[ "$ANDY_NODES" == 1 ]] || server_ip="<gemeinsame IP von keepalived>"
echo "  hosts-Eintrag:   ${server_ip:-<IP des Servers>}  $DOMAIN admin.$DOMAIN  (auf jedem Gerät)"
if [[ "${#generated_secrets[@]}" -gt 0 ]]; then
  echo
  echo "  Neu erzeugte Passwörter – jetzt notieren, sie werden nicht wieder angezeigt:"
  for entry in "${generated_secrets[@]}"; do
    case "${entry%%|*}" in
      keycloak_admin_password) echo "    Keycloak-Admin (admin):  ${entry#*|}" ;;
      step_ca_password) echo "    step-ca (CA-Schlüssel):  ${entry#*|}" ;;
      andy_master_key) echo "    Hauptschlüssel von andy (sichern, ohne ihn sind die Zugangsdaten der Mandanten verloren):  ${entry#*|}" ;;
    esac
  done
else
  echo "  Es wurden keine neuen Passwörter erzeugt."
fi
echo
echo "Fertig. Weitere Läufe: ./setup.sh (aktualisiert), ./setup.sh --reconfigure (Einstellungen ändern)."
