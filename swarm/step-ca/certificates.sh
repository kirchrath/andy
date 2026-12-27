#!/bin/bash
# Functions to issue certificates that are valid for one year with the step-ca of the stack; sourced by
# swarm/kafka/create-certificate.sh and swarm/traefik/create-certificate.sh. Runs on the node of step-ca.

step_ca_service=andy_step-ca
ca_args=(--ca-url https://localhost:9000 --root /home/step/certs/root_ca.crt)

step_ca_container() {
  docker ps --quiet --filter "name=${step_ca_service}." --filter health=healthy | head -n 1
}

wait_for_step_ca() {
  local container=""
  for _ in $(seq 1 60); do
    container="$(step_ca_container)"
    [[ -n "$container" ]] && break
    sleep 2
  done
  [[ -n "$container" ]] || { echo "step-ca is not running (service ${step_ca_service})." >&2; exit 1; }
  echo "$container"
}

# Sets "container" to the running step-ca. The provisioner is called "kafka" because Kafka was the first to need one; its
# certificates are valid for up to one year.
prepare_step_ca() {
  container="$(wait_for_step_ca)"
  if ! docker exec "$container" step ca provisioner list "${ca_args[@]}" | grep -q '"name": "kafka"'; then
    echo "Adding step-ca provisioner \"kafka\" ..."
    docker exec "$container" step ca provisioner add kafka --type JWK --create \
      --password-file /run/secrets/step_ca_password \
      --x509-default-dur 8760h --x509-max-dur 8760h
    docker service update --force --quiet "$step_ca_service" > /dev/null
    container="$(wait_for_step_ca)"
  fi
}
