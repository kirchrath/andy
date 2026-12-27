#!/bin/bash
# Requests the TLS certificate of Andy (valid for one year) from step-ca for three nodes, where every node runs its own Traefik,
# and stores it as the versioned Docker secrets traefik_certificate_v<version> and traefik_key_v<version>.
#
# Usage on the node of step-ca:
#   swarm/traefik/create-certificate.sh <version> <domain>
set -euo pipefail

version="${1:?usage: $0 <version> <domain>}"
domain="${2:?usage: $0 <version> <domain>}"
source "$(dirname "$0")/../step-ca/certificates.sh"
prepare_step_ca

workdir="$(docker exec "$container" mktemp -d)"
echo "Requesting certificate for $domain and admin.$domain ..."
docker exec "$container" step ca certificate "$domain" "$workdir/traefik.crt" "$workdir/traefik.key" "${ca_args[@]}" \
  --provisioner kafka --provisioner-password-file /run/secrets/step_ca_password \
  --san "$domain" --san "admin.$domain" --not-after 8760h
docker exec "$container" cat "$workdir/traefik.crt" | docker secret create "traefik_certificate_v${version}" - > /dev/null
docker exec "$container" cat "$workdir/traefik.key" | docker secret create "traefik_key_v${version}" - > /dev/null
docker exec "$container" sh -c "cd '$workdir' && rm traefik.crt traefik.key && cd / && rmdir '$workdir'"

echo "Created secrets traefik_certificate_v${version} and traefik_key_v${version} (ANDY_TRAEFIK_CERT_VERSION=${version})."
