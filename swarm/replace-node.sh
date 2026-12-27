#!/usr/bin/env bash
# Puts a new device in the place of one that is gone for good, on three nodes (see AGENTS.md, section "Defektes Gerät ersetzen").
#   swarm/replace-node.sh <number of the failed node: 1, 2 or 3>
# Runs on one of the two remaining nodes. It removes the failed node from the swarm, waits until the new device has joined, and
# waits until the new device has all copies of the data. It can be started again if it was interrupted.
set -euo pipefail

STACK="${STACK:-andy}"
# shellcheck source=swarm/cluster.sh
source "$(dirname "$0")/cluster.sh"

fail() { echo "Error: $*" >&2; exit 1; }
log() { printf '\n==> %s\n' "$*"; }

# wait_for <description> <minutes> <check>
wait_for() {
  local deadline=$((SECONDS + $2 * 60))
  echo "  Warten: $1"
  until "$3"; do
    [[ "$SECONDS" -lt "$deadline" ]] || fail "Timeout while waiting for: $1. Start the script again once the cause is found."
    sleep 5
  done
}

number="${1:-}"
[[ "$number" =~ ^[123]$ ]] || fail "usage: $0 <number of the failed node: 1, 2 or 3>"
command -v jq > /dev/null || fail "jq is not installed"
[[ "$(docker node inspect self --format '{{index .Spec.Labels "andy.node"}}')" != "$number" ]] ||
  fail "This is node $number itself. Run the script on one of the other two."
others=()
for other in 1 2 3; do [[ "$other" == "$number" ]] || others+=("$other"); done

etcd() {
  docker exec "$(container_of_copy etcd)" etcdctl --endpoints="http://etcd-${others[0]}:2379,http://etcd-${others[1]}:2379" "$@"
}

node_with_number() { docker node ls --quiet --filter "node.label=andy.node=$number"; }

# The one node without a number that is a manager and ready
new_node() {
  local node
  for node in $(docker node ls --format '{{.ID}} {{.Status}} {{.ManagerStatus}}' | awk '$2 == "Ready" && $3 ~ /^(Reachable|Leader)$/ { print $1 }'); do
    [[ -n "$(docker node inspect "$node" --format '{{index .Spec.Labels "andy.node"}}')" ]] || echo "$node"
  done
}
new_node_joined() { [[ -n "$(new_node)" ]]; }

log "Die beiden übrigen Knoten prüfen"
etcd endpoint health > /dev/null 2>&1 || fail "etcd-${others[0]} and etcd-${others[1]} have to run, otherwise the data has no majority. Nothing was changed."
echo "  etcd-${others[0]} und etcd-${others[1]} laufen"

old="$(node_with_number)"
if [[ -n "$old" ]] && [[ "$(docker node inspect "$old" --format '{{.Status.State}}')" == ready ]]; then
  # A node gets its number after its place in etcd was made free, so there is nothing left to do but wait. Its etcd must not be
  # removed in any case: with the data of a removed member it would never start again.
  if etcd_complete && postgres_complete && kafka_complete; then
    fail "Node $number runs and has its data. Nothing was changed."
  fi
  echo "  Knoten $number ist schon aufgenommen, seine Daten sind noch nicht vollständig"
else
  if [[ -n "$old" ]]; then
    log "Den ausgefallenen Knoten $number entfernen"
    docker node ls --filter "node.label=andy.node=$number"
    echo "Er wird aus dem Verbund entfernt. Er darf danach nur mit 'docker swarm leave --force' und leeren Volumes wieder ans Netz."
    read -r -p "Zum Bestätigen die Nummer $number eingeben: " answer
    [[ "$answer" == "$number" ]] || fail "Not confirmed. Nothing was changed."
    docker node demote "$old" > /dev/null
    docker node rm --force "$old" > /dev/null
  fi

  log "Platz für etcd-$number freimachen"
  # An empty etcd cannot come back as the old member, it has to be a new one.
  member="$(etcd member list | grep "http://etcd-$number:2380" || true)"
  if [[ "$member" == *", unstarted,"* ]]; then
    echo "  schon geschehen"
  else
    [[ -z "$member" ]] || etcd member remove "${member%%,*}"
    etcd member add "etcd-$number" --peer-urls="http://etcd-$number:2380" > /dev/null
  fi
  # Until the next ./setup.sh; an etcd with data ignores the setting.
  arguments="$(docker service inspect "${STACK}_etcd-$number" --format '{{json .Spec.TaskTemplate.ContainerSpec.Args}}' |
    jq -r 'map(sub("^--initial-cluster-state=new$"; "--initial-cluster-state=existing")) | join(" ")')"
  docker service update --quiet --detach --args "$arguments" "${STACK}_etcd-$number" > /dev/null

  if ! new_node_joined; then
    log "Das neue Gerät aufnehmen"
    if [[ "$number" == 1 ]]; then
      echo "Zuerst auf dem neuen Gerät die Daten von step-ca zurückspielen, sonst entsteht eine neue CA (swarm/AGENTS.md, Defektes Gerät ersetzen)."
    fi
    echo "Dann auf dem neuen Gerät (Docker installiert, feste IP-Adresse):"
    docker swarm join-token manager | grep 'docker swarm join'
  fi
  wait_for "das neue Gerät tritt bei (bis zu 60 Minuten)" 60 new_node_joined
  new="$(new_node)"
  [[ "$(wc -w <<< "$new")" -eq 1 ]] || fail "More than one node without the label andy.node."
  docker node update --label-add "andy.node=$number" "$new" > /dev/null
  echo "  $(docker node inspect "$new" --format '{{.Description.Hostname}}') ist jetzt Knoten $number"
fi

log "Die Daten auf das neue Gerät kopieren"
wait_for "etcd" 10 etcd_complete
wait_for "PostgreSQL" 60 postgres_complete
wait_for "Kafka" 60 kafka_complete

cat <<TEXT

Fertig: Alle Daten liegen wieder dreifach vor. Noch zu tun:
  - auf Knoten 1: ./setup.sh
  - auf dem neuen Gerät: Repository klonen, keepalived und die Sicherung einrichten (swarm/AGENTS.md, Drei Knoten, Schritte 4 und 5)
TEXT
