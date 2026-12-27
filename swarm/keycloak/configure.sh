#!/usr/bin/env bash
# Brings the realms of a running Keycloak up to date with the realm files next to this script. Keycloak imports a realm
# file only when the realm does not exist yet, so later additions are applied here (idempotent, run by setup.sh):
#   - realm andy: the service account clients andy-admin and andy with their roles, mapper andy_tenants at andy-frontend,
#     the user profile attribute andy_tenants, and the client secrets of andy-admin and andy (the values of the Docker secrets)
#   - realm andy-admin: the public URL under which the operator signs in (frontendUrl)
#   - both realms: the temporary lock of accounts after failed sign-ins
#
#   swarm/keycloak/configure.sh <keycloak url> <admin password> <client secret of andy-admin> <client secret of andy> <public url of realm andy-admin> <domain>
#
# Optional SMTP server of the realm andy (e-mails of Keycloak): ANDY_SMTP_HOST, ANDY_SMTP_PORT, ANDY_SMTP_FROM, ANDY_SMTP_USER and
# ANDY_SMTP_PASSWORD as environment variables; without ANDY_SMTP_HOST the realm keeps its settings.
#
# Needs curl and jq. Existing clients, mappers and attributes are kept as they are.
set -euo pipefail

if [[ $# -ne 6 ]]; then
  sed -n '2,14p' "$0" | sed 's/^# \{0,1\}//' >&2
  exit 1
fi
keycloak_url=$1 admin_password=$2 admin_client_secret=$3 andy_client_secret=$4 admin_realm_url=$5 domain=$6
realm_file="$(dirname "$0")/andy-realm.json"
service_clients=(andy-admin andy)
frontend_client=andy-frontend
attribute=andy_tenants

token="$(curl -sf "$keycloak_url/realms/master/protocol/openid-connect/token" \
  --data-urlencode client_id=admin-cli --data-urlencode username=admin \
  --data-urlencode "password=$admin_password" --data-urlencode grant_type=password | jq -r .access_token)"

api() {
  local method=$1 path=$2
  shift 2
  curl -sf -X "$method" -H "Authorization: Bearer $token" -H 'Content-Type: application/json' \
    "$keycloak_url/admin/realms$path" "$@"
}

client_uuid() { api GET "/andy/clients?clientId=$1" | jq -r '.[0].id // empty'; }

for service_client in "${service_clients[@]}"; do
  echo "  Realm andy: Client $service_client und sein Service-Konto"
  jq --arg client "$service_client" '{ifResourceExists: "SKIP", clients: [.clients[] | select(.clientId == $client)]}' \
    "$realm_file" | api POST /andy/partialImport --data-binary @- > /dev/null
  # The partial import neither assigns the roles of the service account nor the scope of the client, so both are added
  # here; adding roles that are assigned already changes nothing.
  service_uuid="$(client_uuid "$service_client")"
  management_uuid="$(client_uuid realm-management)"
  roles="$(jq -c --arg client "$service_client" \
    '.users[] | select(.serviceAccountClientId == $client) | .clientRoles["realm-management"][]' "$realm_file" |
    while read -r role; do api GET "/andy/clients/$management_uuid/roles/$(jq -r . <<< "$role")"; done | jq -s -c .)"
  account_id="$(api GET "/andy/clients/$service_uuid/service-account-user" | jq -r .id)"
  api POST "/andy/users/$account_id/role-mappings/clients/$management_uuid" --data-binary "$roles" > /dev/null
  api POST "/andy/clients/$service_uuid/scope-mappings/clients/$management_uuid" --data-binary "$roles" > /dev/null
done

echo "  Realm andy: Mapper $attribute am Client $frontend_client"
frontend_uuid="$(client_uuid "$frontend_client")"
if [[ -z "$(api GET "/andy/clients/$frontend_uuid/protocol-mappers/models" |
  jq -r --arg name "$attribute" '.[] | select(.name == $name) | .id')" ]]; then
  jq --arg client "$frontend_client" --arg name "$attribute" \
    '.clients[] | select(.clientId == $client) | .protocolMappers[] | select(.name == $name)' "$realm_file" |
    api POST "/andy/clients/$frontend_uuid/protocol-mappers/models" --data-binary @- > /dev/null
fi

echo "  Realm andy: Benutzerattribut $attribute im Benutzerprofil"
profile="$(api GET /andy/users/profile)"
if [[ "$(jq --arg name "$attribute" '[.attributes[] | select(.name == $name)] | length' <<< "$profile")" -eq 0 ]]; then
  definition="$(jq --arg name "$attribute" '.components["org.keycloak.userprofile.UserProfileProvider"][0].config
    ["kc.user.profile.config"][0] | fromjson | .attributes[] | select(.name == $name)' "$realm_file")"
  jq --argjson definition "$definition" '.attributes += [$definition]' <<< "$profile" |
    api PUT /andy/users/profile --data-binary @- > /dev/null
fi

for secret_client in andy-admin andy; do
  echo "  Realm andy: Secret des Clients $secret_client"
  if [[ "$secret_client" == andy-admin ]]; then client_secret=$admin_client_secret; else client_secret=$andy_client_secret; fi
  secret_uuid="$(client_uuid "$secret_client")"
  api GET "/andy/clients/$secret_uuid" | jq --arg secret "$client_secret" '.secret = $secret' |
    api PUT "/andy/clients/$secret_uuid" --data-binary @- > /dev/null
done

echo "  Realm andy-admin: Adresse $admin_realm_url"
jq -n --arg url "$admin_realm_url" '{attributes: {frontendUrl: $url}}' | api PUT /andy-admin --data-binary @- > /dev/null

for locked_realm in andy andy-admin; do
  echo "  Realm $locked_realm: Sperre nach Fehlversuchen"
  jq '{bruteForceProtected, permanentLockout, failureFactor, waitIncrementSeconds, maxFailureWaitSeconds, maxDeltaTimeSeconds}' \
    "$(dirname "$0")/$locked_realm-realm.json" | api PUT "/$locked_realm" --data-binary @- > /dev/null
done

# The realm files name andy.internal; the domain of the stack is set at the frontend clients (the import happens once).
for client_realm in andy:andy-frontend:"$domain":5173 andy-admin:admin-frontend:"admin.$domain":5174; do
  IFS=: read -r realm client host dev_port <<< "$client_realm"
  echo "  Realm $realm: Adressen des Clients $client auf $host"
  client_id="$(api GET "/$realm/clients?clientId=$client" | jq -r '.[0].id')"
  api GET "/$realm/clients/$client_id" | jq --arg host "$host" --arg dev "http://localhost:$dev_port" \
    '.redirectUris = ["https://\($host)/*", "\($dev)/*"] | .webOrigins = ["https://\($host)", $dev]
     | .attributes["post.logout.redirect.uris"] = "https://\($host)/*##\($dev)/*"' |
    api PUT "/$realm/clients/$client_id" --data-binary @- > /dev/null
done

if [[ -n "${ANDY_SMTP_HOST:-}" ]]; then
  echo "  Realm andy: SMTP-Server $ANDY_SMTP_HOST"
  jq -n --arg host "$ANDY_SMTP_HOST" --arg port "${ANDY_SMTP_PORT:-587}" --arg from "${ANDY_SMTP_FROM:?ANDY_SMTP_FROM is missing}" \
    --arg user "${ANDY_SMTP_USER:-}" --arg password "${ANDY_SMTP_PASSWORD:-}" \
    '{smtpServer: {host: $host, port: $port, from: $from, auth: "true", user: $user, password: $password, starttls: "true", ssl: "false"}}' |
    api PUT /andy --data-binary @- > /dev/null
fi
