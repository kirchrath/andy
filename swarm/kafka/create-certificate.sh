#!/bin/bash
# Requests the TLS certificate for Kafka (valid for one year) from step-ca and stores it as the
# versioned Docker secrets kafka_keystore_v<version> and kafka_keystore_password_v<version>. The root certificate that belongs
# to it becomes the Docker config andy_root_ca_v<version>, so that the services find it on every node.
# On first use it adds the step-ca provisioner "kafka" (max. one year) and restarts step-ca.
#
# Usage on the server (stack "andy" with step-ca running):
#   swarm/kafka/create-certificate.sh <version>
set -euo pipefail

version="${1:?usage: $0 <version>}"
source "$(dirname "$0")/../step-ca/certificates.sh"
prepare_step_ca

workdir="$(docker exec "$container" mktemp -d)"
keystore_password="$(openssl rand -base64 24 | tr -d '\n')"

echo "Requesting certificate ..."
docker exec "$container" step ca certificate kafka "$workdir/kafka.crt" "$workdir/kafka.key" "${ca_args[@]}" \
  --provisioner kafka --provisioner-password-file /run/secrets/step_ca_password \
  --san kafka --san kafka-1 --san kafka-2 --san kafka-3 --san localhost --san andy.internal --not-after 8760h
printf '%s' "$keystore_password" | docker exec -i "$container" sh -c "cat > '$workdir/password'"
docker exec "$container" step certificate p12 "$workdir/kafka.p12" "$workdir/kafka.crt" "$workdir/kafka.key" \
  --password-file "$workdir/password"

docker exec "$container" cat /home/step/certs/root_ca.crt | docker config create "andy_root_ca_v${version}" - > /dev/null
docker exec "$container" cat "$workdir/kafka.p12" | docker secret create "kafka_keystore_v${version}" - > /dev/null
printf '%s' "$keystore_password" | docker secret create "kafka_keystore_password_v${version}" - > /dev/null
docker exec "$container" sh -c "cd '$workdir' && rm kafka.crt kafka.key kafka.p12 password && cd / && rmdir '$workdir'"

echo "Created secrets kafka_keystore_v${version} and kafka_keystore_password_v${version} and config andy_root_ca_v${version}."
echo "Deploy with: ANDY_KAFKA_CERT_VERSION=${version} docker stack deploy -c swarm/step-ca.yml -c swarm/infrastructure.yml -c swarm/postgres.yml -c swarm/kafka.yml -c swarm/kafka-init.yml andy"
