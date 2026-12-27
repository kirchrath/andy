# Functions about the state of the three nodes, for setup.sh and replace-node.sh (sourced). They ask the containers of the
# node they run on, whichever of the three it is.
# shellcheck shell=bash

# The numbers (label andy.node) of all nodes that have one.
node_numbers() {
  docker node ls --quiet | xargs docker node inspect --format '{{index .Spec.Labels "andy.node"}}' | sed '/^$/d' | sort | xargs
}

# container_of_copy <etcd|postgres|kafka> – the container of this node
container_of_copy() {
  local number
  for number in 1 2 3; do
    docker ps -q --filter "label=com.docker.swarm.service.name=${STACK}_$1-$number"
  done | head -n 1
}

etcd_complete() {
  docker exec "$(container_of_copy etcd)" etcdctl --endpoints=http://etcd-1:2379,http://etcd-2:2379,http://etcd-3:2379 endpoint health > /dev/null 2>&1
}

# The active database runs and both others receive its changes; a copy that lost the connection is only "running".
postgres_complete() {
  docker exec "$(container_of_copy postgres)" with-patroni patronictl list --format json 2> /dev/null |
    jq -e '([.[] | select(.Role == "Leader" and .State == "running")] | length) == 1 and
      ([.[] | select(.Role != "Leader" and .State == "streaming")] | length) == 2' > /dev/null 2>&1
}

# All three brokers are there and have every message.
kafka_complete() {
  docker exec "$(container_of_copy kafka)" bash -c '
    unset KAFKA_OPTS
    umask 077
    cat > /tmp/admin.properties <<CLIENT
security.protocol=SASL_SSL
sasl.mechanism=SCRAM-SHA-512
sasl.jaas.config=org.apache.kafka.common.security.scram.ScramLoginModule required username="admin" password="$(< /run/secrets/kafka_admin_password)";
ssl.truststore.type=PEM
ssl.truststore.location=/step/certs/root_ca.crt
CLIENT
    tool() { "/opt/kafka/bin/$1" --bootstrap-server kafka-1:9094,kafka-2:9094,kafka-3:9094 --command-config /tmp/admin.properties "${@:2}"; }
    [[ "$(tool kafka-broker-api-versions.sh 2> /dev/null | grep -c "^kafka-")" -eq 3 ]] || exit 1
    behind="$(tool kafka-topics.sh --describe --under-replicated-partitions 2> /dev/null)" && [[ -z "$behind" ]]' > /dev/null 2>&1
}
