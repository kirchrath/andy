#!/usr/bin/env bash
# Sets up Andy in the Docker Swarm of this machine, for the first start and for every later one (idempotent).
#
#   ./setup.sh                  set up or update the stack; asks only for what is missing
#   ./setup.sh --reconfigure    ask for all settings again (AI providers, host, mail accounts, Kafka clusters), current values as default
#   ./setup.sh --no-build       do not build the images (they have to exist in the versions of the pom.xml files)
#
# What it does: initializes the swarm, creates all secrets (generated passwords are shown once at the end), asks for
# the AI providers, the mail accounts, the foreign Kafka clusters and the Outlook directory, builds the images, deploys the stack in the right order (step-ca first,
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
KAFKA_SERVICES=(core task alert note appointment project mail kafka graph admin)
STACK_FILES=(infrastructure kafka andy-core andy-task andy-alert andy-note andy-appointment andy-project andy-mail andy-kafka andy-graph frontend andy-admin admin-frontend)
BACKENDS=(andy-core andy-task andy-alert andy-note andy-appointment andy-project andy-mail andy-kafka andy-graph andy-admin)
READY_TIMEOUT_SECONDS=600

reconfigure=false
build=true
for argument in "$@"; do
  case "$argument" in
    --reconfigure) reconfigure=true ;;
    --no-build) build=false ;;
    -h | --help)
      sed -n '2,13p' "$0" | sed 's/^# \{0,1\}//'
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
    for variable in ANDY_KAFKA_HOST ANDY_AI_PERSONAL_TYPE ANDY_AI_PERSONAL_MODEL ANDY_AI_PERSONAL_BASE_URL \
      ANDY_AI_WORK_TYPE ANDY_AI_WORK_MODEL ANDY_AI_WORK_BASE_URL ANDY_KAFKA_CERT_CA ANDY_OUTLOOK_DIR \
      ANDY_OUTLOOK_AREA; do
      printf '%s=%q\n' "$variable" "${!variable:-}"
    done
  } > "$CONFIG_FILE"
}

ask_ai_provider() {
  local area=$1 label=$2
  local type_var="ANDY_AI_${area}_TYPE" model_var="ANDY_AI_${area}_MODEL" url_var="ANDY_AI_${area}_BASE_URL"
  echo "KI-Anbieter für den Lebensbereich '$label':"
  ask "$type_var" "  Typ (ollama, anthropic oder openai)"
  [[ "${!type_var}" =~ ^(ollama|anthropic|openai)$ ]] || fail "Unknown AI type '${!type_var}'."
  ask "$model_var" "  Modell"
  [[ -n "${!model_var}" ]] || fail "The model must not be empty."
  # An empty base url means the default address of the type; it is asked once and kept (also when empty).
  if [[ -z "${!url_var+x}" || "$reconfigure" == true ]]; then
    require_interactive "$url_var"
    local answer
    read -r -p "  Basis-URL (leer = Standard des Typs)${!url_var:+ [${!url_var}]}: " answer
    printf -v "$url_var" '%s' "${answer:-${!url_var:-}}"
  fi
  export "$type_var" "$model_var" "$url_var"
}

ensure_api_key_secret() {
  local area=$1 label=$2 name key
  # tr instead of ${area,,}: the bash 3.2 of macOS does not know it
  name="andy_core_ai_$(printf '%s' "$area" | tr '[:upper:]' '[:lower:]')_api_key"
  if secret_exists "$name"; then
    [[ "$reconfigure" == true ]] &&
      echo "  Hinweis: Das Secret $name ist unveränderlich und im Einsatz; zum Ändern den Stack entfernen (docker stack rm $STACK), das Secret löschen und ./setup.sh erneut ausführen."
    return 0
  fi
  key="$(ask_secret "API-Key des Anbieters für '$label' (bei Ollama beliebig, z. B. none)")"
  [[ -n "$key" ]] || fail "The API key must not be empty."
  printf '%s' "$key" | docker secret create "$name" - > /dev/null
  echo "  created secret $name"
}

# Builds mail-accounts.yml from the answers and stores it as the secret mail_accounts_v<n>.
create_mail_accounts_secret() {
  local version=$1 yaml='app:
  mail:
    accounts:' name username password area host port count=0
  echo "E-Mail-Konten für andy-mail (leerer Name beendet die Eingabe):"
  while true; do
    read -r -p "  Name des Kontos (z. B. privat): " name
    [[ -z "$name" ]] && break
    [[ "$name" =~ ^[A-Za-z0-9_-]+$ ]] || { echo "  Nur Buchstaben, Ziffern, - und _ erlaubt."; continue; }
    read -r -p "  Adresse (Benutzername): " username
    password="$(ask_secret "  App-Passwort")"
    read -r -p "  Lebensbereich (PERSONAL oder WORK): " area
    [[ "$area" =~ ^(PERSONAL|WORK)$ ]] || { echo "  Der Lebensbereich muss PERSONAL oder WORK sein."; continue; }
    read -r -p "  IMAP-Host (leer = imap.gmail.com): " host
    port=""
    [[ -n "$host" ]] && read -r -p "  IMAP-Port (leer = 993): " port
    yaml+=$'\n'"      ${name}:"
    yaml+=$'\n'"        username: \"$(json_escape "$username")\""
    yaml+=$'\n'"        password: \"$(json_escape "$password")\""
    yaml+=$'\n'"        area: ${area}"
    [[ -n "$host" ]] && yaml+=$'\n'"        host: ${host}"
    [[ -n "$port" ]] && yaml+=$'\n'"        port: ${port}"
    count=$((count + 1))
  done
  [[ "$count" -gt 0 ]] || fail "At least one mail account is needed (andy-mail does not start without)."
  printf '%s\n' "$yaml" | docker secret create "mail_accounts_v${version}" - > /dev/null
  echo "  created secret mail_accounts_v${version}"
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

step_ca_healthy() { [[ -n "$(docker ps --filter "name=${STACK}_step-ca" --filter health=healthy --quiet)" ]]; }

deploy() {
  local args=() file
  for file in "$@"; do args+=(-c "swarm/${file}.yml"); done
  docker stack deploy "${args[@]}" "$STACK"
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

# Builds kafka-sources.yml from the answers and stores it as the secret kafka_sources_v<n>. No cluster is fine: the
# service then reads nothing.
create_kafka_sources_secret() {
  local version=$1 yaml='app:
  sources:
    clusters:' name servers area topic_pattern username password mechanism module protocol choice count=0
  echo "Fremde Kafka-Cluster für andy-kafka (Warnungen aus deren dlt-Topics; leerer Name beendet die Eingabe):"
  while true; do
    read -r -p "  Name des Clusters (z. B. partner): " name
    [[ -z "$name" ]] && break
    [[ "$name" =~ ^[A-Za-z0-9_-]+$ ]] || { echo "  Nur Buchstaben, Ziffern, - und _ erlaubt."; continue; }
    read -r -p "  Bootstrap-Server (host:port, mehrere mit Komma): " servers
    [[ -n "$servers" ]] || { echo "  Die Adresse fehlt."; continue; }
    read -r -p "  Lebensbereich (PERSONAL oder WORK): " area
    [[ "$area" =~ ^(PERSONAL|WORK)$ ]] || { echo "  Der Lebensbereich muss PERSONAL oder WORK sein."; continue; }
    read -r -p "  Topic-Muster (Regex, leer = alle Topics, die auf dlt enden): " topic_pattern
    read -r -p "  Benutzer (leer = ohne Anmeldung): " username
    mechanism="" module="" protocol=""
    if [[ -n "$username" ]]; then
      read -r -p "  Anmeldeverfahren des Clusters (1 = SCRAM-SHA-512, 2 = SCRAM-SHA-256, 3 = PLAIN) [1]: " choice
      case "${choice:-1}" in
        1) mechanism=SCRAM-SHA-512 module=scram.ScramLoginModule ;;
        2) mechanism=SCRAM-SHA-256 module=scram.ScramLoginModule ;;
        3) mechanism=PLAIN module=plain.PlainLoginModule ;;
        *) echo "  Bitte 1, 2 oder 3 eingeben."; continue ;;
      esac
      read -r -p "  Verbindung (1 = mit TLS, SASL_SSL; 2 = ohne TLS, SASL_PLAINTEXT) [1]: " choice
      case "${choice:-1}" in
        1) protocol=SASL_SSL ;;
        2) protocol=SASL_PLAINTEXT ;;
        *) echo "  Bitte 1 oder 2 eingeben."; continue ;;
      esac
      password="$(ask_secret "  Passwort")"
    fi
    yaml+=$'\n'"      ${name}:"
    yaml+=$'\n'"        bootstrap-servers: \"$(json_escape "$servers")\""
    yaml+=$'\n'"        area: ${area}"
    [[ -n "$topic_pattern" ]] && yaml+=$'\n'"        topic-pattern: \"$(json_escape "$topic_pattern")\""
    if [[ -n "$username" ]]; then
      yaml+=$'\n'"        properties:"
      yaml+=$'\n'"          security.protocol: ${protocol}"
      yaml+=$'\n'"          sasl.mechanism: ${mechanism}"
      yaml+=$'\n'"          sasl.jaas.config: \"org.apache.kafka.common.security.${module} required username=\\\"$(json_escape "$(json_escape "$username")")\\\" password=\\\"$(json_escape "$(json_escape "$password")")\\\";\""
    fi
    count=$((count + 1))
  done
  [[ "$count" -gt 0 ]] || yaml='app:
  sources:
    clusters: {}'
  printf '%s\n' "$yaml" | docker secret create "kafka_sources_v${version}" - > /dev/null
  echo "  created secret kafka_sources_v${version}"
}

# Reads a Docker secret from the running container of a service of the stack (Docker shows no secret values).
secret_of_service() {
  local service=$1 file=$2 container
  container="$(docker ps -q --filter "label=com.docker.swarm.service.name=${STACK}_${service}" | head -n 1)"
  [[ -n "$container" ]] || fail "The service $service is not running."
  docker exec "$container" cat "/run/secrets/$file"
}

keycloak_admin_password() { secret_of_service keycloak keycloak_admin_password; }

# create_keycloak_user <admin password> <realm> [realm role] – the role is assigned to a newly created account only.
create_keycloak_user() {
  local admin_password=$1 realm=$2 role=${3:-} username email first_name last_name password token existing user_id
  echo "Konto in Keycloak (Realm '$realm'${role:+, Rolle '$role'}):"
  read -r -p "  Benutzername: " username
  read -r -p "  E-Mail: " email
  read -r -p "  Vorname (erscheint im Benutzermenü): " first_name
  read -r -p "  Nachname: " last_name
  password="$(ask_secret "  Passwort")"
  [[ -n "$username" && -n "$password" ]] || fail "Username and password must not be empty."

  wait_until "Keycloak" "curl -sf '$KEYCLOAK_LOCAL_URL/realms/$KEYCLOAK_REALM' > /dev/null"
  token="$(curl -sf "$KEYCLOAK_LOCAL_URL/realms/master/protocol/openid-connect/token" \
    --data-urlencode client_id=admin-cli --data-urlencode username=admin \
    --data-urlencode "password=$admin_password" --data-urlencode grant_type=password |
    sed -n 's/.*"access_token":"\([^"]*\)".*/\1/p')" || true
  [[ -n "$token" ]] || fail "Could not sign in to Keycloak as admin (wrong password?)."

  existing="$(curl -sf -H "Authorization: Bearer $token" \
    "$KEYCLOAK_LOCAL_URL/admin/realms/$KEYCLOAK_REALM/users?username=$(printf '%s' "$username" | sed 's/ /%20/g')&exact=true")"
  if [[ "$existing" != "[]" ]]; then
    echo "  Der Benutzer '$username' gibt es schon; nichts geändert."
    return 0
  fi
  curl -sf -X POST -H "Authorization: Bearer $token" -H 'Content-Type: application/json' \
    "$KEYCLOAK_LOCAL_URL/admin/realms/$KEYCLOAK_REALM/users" \
    -d "{\"username\":\"$(json_escape "$username")\",\"email\":\"$(json_escape "$email")\",\"firstName\":\"$(json_escape "$first_name")\",\"lastName\":\"$(json_escape "$last_name")\",\"enabled\":true,\"emailVerified\":true,\"credentials\":[{\"type\":\"password\",\"value\":\"$(json_escape "$password")\",\"temporary\":false}]}" ||
    fail "Creating the Keycloak user failed."
  echo "  Benutzer '$username' angelegt."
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
ask ANDY_KAFKA_HOST "Adresse, die Kafka externen Clients mitteilt" "$DOMAIN:7094"
ask_ai_provider PERSONAL Privat
ask_ai_provider WORK Beruflich
ask ANDY_OUTLOOK_DIR "Verzeichnis, in das das Outlook-Plugin E-Mails schreibt (absolut)" "$HOME/andy-inbox/outlook"
[[ "$ANDY_OUTLOOK_DIR" == /* ]] || fail "Das Outlook-Verzeichnis muss ein absoluter Pfad sein: $ANDY_OUTLOOK_DIR"
ask ANDY_OUTLOOK_AREA "Lebensbereich der Outlook-E-Mails (PERSONAL oder WORK)" WORK
[[ "$ANDY_OUTLOOK_AREA" == PERSONAL || "$ANDY_OUTLOOK_AREA" == WORK ]] ||
  fail "Der Lebensbereich muss PERSONAL oder WORK sein: $ANDY_OUTLOOK_AREA"
mkdir -p "$ANDY_OUTLOOK_DIR"
export ANDY_OUTLOOK_DIR ANDY_OUTLOOK_AREA
save_config
echo "  gespeichert in $CONFIG_FILE"

log "Secrets"
generate_secret step_ca_password true
generate_secret postgres_password
generate_secret keycloak_db_password
generate_secret andy_db_password
generate_secret keycloak_admin_password true
generate_secret kafka_admin_password
for service in "${KAFKA_SERVICES[@]}"; do generate_secret "kafka_andy_${service}_password"; done
# Set in Keycloak as the secret of the service account client andy-admin (swarm/keycloak/configure.sh).
generate_secret keycloak_andy_admin_client_secret
ensure_api_key_secret PERSONAL Privat
ensure_api_key_secret WORK Beruflich

mail_version="$(latest_secret_version mail_accounts)"
if [[ "$mail_version" -eq 0 ]]; then
  create_mail_accounts_secret 1
  mail_version=1
elif [[ "$reconfigure" == true ]] && ask_yes_no "Neue Version der E-Mail-Konten anlegen (aktuell v$mail_version)?" n; then
  mail_version=$((mail_version + 1))
  create_mail_accounts_secret "$mail_version"
fi
export ANDY_MAIL_ACCOUNTS_VERSION="$mail_version"

sources_version="$(latest_secret_version kafka_sources)"
if [[ "$sources_version" -eq 0 ]]; then
  create_kafka_sources_secret 1
  sources_version=1
elif [[ "$reconfigure" == true ]] && ask_yes_no "Neue Version der fremden Kafka-Cluster anlegen (aktuell v$sources_version)?" n; then
  sources_version=$((sources_version + 1))
  create_kafka_sources_secret "$sources_version"
fi
export ANDY_KAFKA_SOURCES_VERSION="$sources_version"

log "Versionen"
for backend in "${BACKENDS[@]}"; do
  variable="ANDY_$(echo "${backend#andy-}" | tr '[:lower:]' '[:upper:]')_VERSION"
  export "$variable=$(pom_version "$backend")"
  echo "  $variable=${!variable}"
done
ANDY_FRONTEND_VERSION="$(sed -n 's/^  "version": "\(.*\)",$/\1/p' frontend/package.json | head -n 1)"
export ANDY_FRONTEND_VERSION
echo "  ANDY_FRONTEND_VERSION=$ANDY_FRONTEND_VERSION"
ANDY_ADMIN_FRONTEND_VERSION="$(sed -n 's/^  "version": "\(.*\)",$/\1/p' admin-frontend/package.json | head -n 1)"
export ANDY_ADMIN_FRONTEND_VERSION
echo "  ANDY_ADMIN_FRONTEND_VERSION=$ANDY_ADMIN_FRONTEND_VERSION"
export ANDY_KAFKA_HOST
unset ANDY_KEYCLOAK_URL

if [[ "$build" == true ]]; then
  log "Images bauen (./build.sh --skip-tests)"
  ./build.sh --skip-tests
fi

first_start=false
if ! docker service ls --format '{{.Name}}' | grep -q "^${STACK}_step-ca\$"; then
  first_start=true
  log "Erster Start: Infrastruktur ohne Kafka deployen"
  # Kafka needs a certificate of step-ca, which can only be created once step-ca runs.
  export ANDY_KAFKA_CERT_VERSION=1
  deploy infrastructure
  wait_until "step-ca" step_ca_healthy
  # Traefik starts before step-ca and has no certificate for the domain yet.
  docker service update --force --quiet "${STACK}_traefik" > /dev/null
fi

log "Kafka-Zertifikat"
# Kafka checks its own certificate against the root certificate of step-ca at startup. Docker secrets survive a removed
# stack, the CA does not if its volume was removed; the fingerprint of the CA the certificate was issued by is therefore
# remembered, and a new certificate is created when the CA is another one.
ca_fingerprint="$(docker exec "$(docker ps -q -f "name=${STACK}_step-ca" | head -n 1)" cat /home/step/certs/root_ca.crt |
  openssl x509 -noout -fingerprint -sha256)"
cert_version="$(latest_secret_version kafka_keystore)"
if [[ "$cert_version" -eq 0 ]]; then
  cert_version=1
  swarm/kafka/create-certificate.sh "$cert_version"
elif [[ "${ANDY_KAFKA_CERT_CA:-}" == "$ca_fingerprint" ]]; then
  echo "  vorhanden (Version $cert_version); jährlich erneuern: swarm/kafka/create-certificate.sh $((cert_version + 1)) und ./setup.sh"
elif [[ -n "${ANDY_KAFKA_CERT_CA:-}" ]] ||
  ask_yes_no "Zertifikat Version $cert_version: Ob es zur aktuellen CA von step-ca passt, ist unbekannt. Neue Version erzeugen?" y; then
  [[ -z "${ANDY_KAFKA_CERT_CA:-}" ]] || echo "  step-ca hat eine andere CA als beim letzten Mal; das Kafka-Zertifikat wird neu ausgestellt."
  cert_version=$((cert_version + 1))
  swarm/kafka/create-certificate.sh "$cert_version"
fi
ANDY_KAFKA_CERT_CA="$ca_fingerprint"
save_config
export ANDY_KAFKA_CERT_VERSION="$cert_version"

log "Gesamten Stack deployen"
deploy "${STACK_FILES[@]}"
log "Auf die Services warten (bis zu $((READY_TIMEOUT_SECONDS / 60)) Minuten)"
wait_until "all services" all_services_ready
if [[ "$build" == true ]]; then
  log "Services mit neu gebauten Images neu starten"
  restart_outdated_services
  wait_until "all services" all_services_ready
fi
docker stack services "$STACK" --format 'table {{.Name}}\t{{.Replicas}}\t{{.Image}}'

log "Keycloak-Realms aktualisieren"
# Keycloak imports a realm file only once; configure.sh adds what came later and sets the client secret of andy-admin.
wait_until "Keycloak" "curl -sf '$KEYCLOAK_LOCAL_URL/realms/$KEYCLOAK_OPERATOR_REALM' > /dev/null"
swarm/keycloak/configure.sh "$KEYCLOAK_LOCAL_URL" "$(keycloak_admin_password)" \
  "$(secret_of_service andy-admin app.keycloak.client-secret)" "https://admin.$DOMAIN/auth"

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
echo "  hosts-Eintrag:   ${server_ip:-<IP des Servers>}  $DOMAIN admin.$DOMAIN  (auf jedem Gerät)"
if [[ "${#generated_secrets[@]}" -gt 0 ]]; then
  echo
  echo "  Neu erzeugte Passwörter – jetzt notieren, sie werden nicht wieder angezeigt:"
  for entry in "${generated_secrets[@]}"; do
    case "${entry%%|*}" in
      keycloak_admin_password) echo "    Keycloak-Admin (admin):  ${entry#*|}" ;;
      step_ca_password) echo "    step-ca (CA-Schlüssel):  ${entry#*|}" ;;
    esac
  done
else
  echo "  Es wurden keine neuen Passwörter erzeugt."
fi
echo
echo "Fertig. Weitere Läufe: ./setup.sh (aktualisiert), ./setup.sh --reconfigure (Einstellungen ändern)."
