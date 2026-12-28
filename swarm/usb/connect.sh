#!/bin/bash
# Connects the three nodes that the USB stick installed: Docker Swarm with the numbers of the nodes, a test of the encrypted network,
# the repository in /opt/andy and keepalived. Runs on your own computer (macOS or Linux) over SSH and can be started again at any time.
#
#   swarm/usb/connect.sh
#
# Settings: swarm/usb/usb.env, the same as for build.sh. ./setup.sh is not started, because it shows passwords only once.
set -euo pipefail

cd "$(dirname "$0")"
# shellcheck source=swarm/usb/settings.sh
source ./settings.sh

test_image=alpine:3.23
repository=https://github.com/kirchrath/andy.git

log() { printf '\n==> %s\n' "$*"; }

# on <number> <command>: runs the command as root on this node
on() {
  local number=$1
  shift
  # shellcheck disable=SC2029
  ssh -o BatchMode=yes -o StrictHostKeyChecking=accept-new -o ConnectTimeout=5 -o IdentitiesOnly=yes -i "${SSH_PUBLIC_KEY%.pub}" \
    "andy@${NODES[$((number - 1))]}" "sudo bash -c $(printf '%q' "set -euo pipefail; $*")"
}

swarm_state() { on "$1" "docker info --format '{{.Swarm.LocalNodeState}}'" < /dev/null; }

# test_network <number>: node 1 has to reach a container on this node, and the packets have to be encrypted
test_network() {
  local number=$1 result=0
  on "$number" "docker rm -f andy-network-test > /dev/null 2>&1 || true
    docker run --quiet --detach --rm --name andy-network-test --network andy-network-test $test_image sleep 300" < /dev/null > /dev/null
  # The keys exist only while a container uses the network, so they are checked before it is removed.
  on 1 "docker rm -f andy-network-ping > /dev/null 2>&1 || true
    docker run --quiet --detach --rm --name andy-network-ping --network andy-network-test $test_image sleep 300
    trap 'docker rm -f andy-network-ping' EXIT
    for _ in {1..10}; do
      if docker exec andy-network-ping ping -c 2 -W 2 andy-network-test; then
        ip xfrm state | grep 'dst ${NODES[$((number - 1))]}'
        exit
      fi
      sleep 3
    done
    exit 1" < /dev/null > /dev/null 2>&1 || result=1
  on "$number" "docker rm -f andy-network-test" < /dev/null > /dev/null || true
  return "$result"
}

read_settings usb.env

log "Geräte prüfen"
for number in 1 2 3; do
  found="$(on "$number" "cat /etc/andy-node" < /dev/null)" ||
    fail "Node $number (${NODES[$((number - 1))]}) cannot be reached over SSH, or the USB stick did not install it. If your key has a passphrase, run ssh-add ${SSH_PUBLIC_KEY%.pub} first. After a replacement remove the old key of the device: ssh-keygen -R ${NODES[$((number - 1))]}"
  [[ "$found" == "$number" ]] || fail "${NODES[$((number - 1))]} was installed as node $found, not $number."
  # After a lost first answer the service itself waits many minutes before it asks again.
  on "$number" "synchronized() { [[ \$(timedatectl show --property NTPSynchronized --value) == yes ]]; }
    synchronized || systemctl restart systemd-timesyncd
    for _ in {1..30}; do if synchronized; then exit; fi; sleep 1; done; exit 1" < /dev/null ||
    fail "The clock of node $number is not synchronized. Can it reach a time server on the internet (UDP 123)?"
  echo "  Knoten $number: ${NODES[$((number - 1))]}"
done

# Before the swarm, because the replacement of node 1 needs swarm/backup/restore.sh before it joins.
log "Repository"
for number in 1 2 3; do
  on "$number" "[[ -d /opt/andy ]] || { install -d -o andy -g andy /opt/andy; if ! sudo -u andy git clone --quiet --config advice.detachedHead=false --branch $RELEASE $repository /opt/andy; then rmdir /opt/andy 2> /dev/null || true; exit 1; fi; }" < /dev/null ||
    fail "$RELEASE could not be fetched from $repository. Does the tag exist?"
  echo "  Knoten $number: $(on "$number" "sudo -u andy git -C /opt/andy describe --tags --always" < /dev/null)"
done

log "Verbund"
first=""
missing=""
cluster=""
for number in 1 2 3; do
  case "$(swarm_state "$number")" in
    active)
      id="$(on "$number" "docker info --format '{{.Swarm.Cluster.ID}}'" < /dev/null)"
      [[ -n "$id" ]] || fail "Node $number is in a swarm, but not as a manager."
      [[ -z "$cluster" || "$cluster" == "$id" ]] || fail "Node $number is in another swarm than node $first."
      cluster=$id
      first="${first:-$number}"
      ;;
    inactive) missing="$missing $number" ;;
    *) fail "The swarm of node $number is not healthy, see 'docker info' there." ;;
  esac
done
if [[ -n "$missing" && -n "$first" ]]; then
  # A failed answer must not look like a swarm without services.
  services="$(on "$first" "docker service ls --quiet" < /dev/null)" || fail "Node $first does not tell whether Andy already runs. Try again."
  # The place of the old node has to be made free first, and node 1 needs the data of step-ca before it joins.
  [[ -z "$services" ]] || fail "Andy already runs, but node$missing is not part of it. Replace it with swarm/replace-node.sh (swarm/AGENTS.md, Defektes Gerät ersetzen)."
fi
if [[ -z "$first" ]]; then
  first=1
  on 1 "docker swarm init --advertise-addr $NODE_1" < /dev/null > /dev/null
  missing=" 2 3"
fi
for number in $missing; do
  # The token goes from node to node through this script, it is never stored.
  on "$first" "docker swarm join-token --quiet manager" < /dev/null |
    on "$number" "read -r token; docker swarm join --token \"\$token\" --advertise-addr ${NODES[$((number - 1))]} ${NODES[$((first - 1))]}:2377" > /dev/null
done
for number in 1 2 3; do
  id="$(on "$number" "docker info --format '{{.Swarm.NodeID}}'" < /dev/null)"
  label="$(on 1 "docker node inspect $id --format '{{index .Spec.Labels \"andy.node\"}}'" < /dev/null)"
  [[ -z "$label" || "$label" == "$number" ]] || fail "Node $number already has the label andy.node=$label."
  [[ -n "$label" ]] || on 1 "docker node update --label-add andy.node=$number $id" < /dev/null > /dev/null
done
on 1 "docker node ls --format '  {{.Hostname}}: {{.Status}}, {{.ManagerStatus}}'" < /dev/null

log "Verschlüsseltes Netz prüfen"
on 1 "docker network inspect andy-network-test > /dev/null 2>&1 || docker network create --driver overlay --attachable --opt encrypted andy-network-test" < /dev/null > /dev/null
failed=""
for number in 2 3; do
  if test_network "$number"; then echo "  Knoten 1 erreicht Knoten $number"; else failed="$failed $number"; fi
done
on 1 "for _ in 1 2 3 4 5; do docker network rm andy-network-test > /dev/null 2>&1 && break; sleep 2; done" < /dev/null
[[ -z "$failed" ]] || fail "The encrypted network from node 1 to node$failed does not work. Something between the devices blocks UDP 4789 or the IP protocol 50 (ESP)."

log "keepalived"
# All nodes need the same password. One that exists stays, so a replaced node gets the one of the others.
password=""
for number in 1 2 3; do
  [[ -n "$password" ]] || password="$(on "$number" "sed -n 's/^ *auth_pass //p' /etc/keepalived/keepalived.conf 2> /dev/null || true" < /dev/null)"
done
[[ -n "$password" ]] || password="$(openssl rand -hex 4)"
for number in 1 2 3; do
  # Only when something changed, because a restart moves the shared address for a moment.
  printf '%s\n' "$password" | on "$number" "IFS= read -r password
    install=(/opt/andy/swarm/keepalived/install.sh $SHARED_ADDRESS/$PREFIX_LENGTH ${NODES[*]})
    if [[ \"\$(KEEPALIVED_PRINT=1 \"\${install[@]}\" <<< \"\$password\")\" == \"\$(cat /etc/keepalived/keepalived.conf 2> /dev/null)\" ]]; then exit; fi
    \"\${install[@]}\" <<< \"\$password\" > /dev/null"
  echo "  Knoten $number: eingerichtet"
done

if [[ -n "${AGE_RECIPIENT:-}" && -n "${S3_URI:-}" ]]; then
  log "Sicherung vorbereiten"
  for number in 1 2 3; do
    printf 'AGE_RECIPIENT=%q\nS3_URI=%q\n' "$AGE_RECIPIENT" "$S3_URI" | on "$number" "umask 077
      [[ -f /etc/andy-backup.env ]] || cat > /etc/andy-backup.env
      install -m 0644 /opt/andy/swarm/backup/andy-backup.service /opt/andy/swarm/backup/andy-backup.timer /etc/systemd/system/
      systemctl daemon-reload"
    echo "  Knoten $number: vorbereitet, noch nicht eingeschaltet"
  done
fi

cat <<TEXT

Fertig. Jetzt Andy auf Knoten 1 einrichten:
  ssh -t andy@$NODE_1 'cd /opt/andy && ./setup.sh'
Danach weiter mit docs/online-betrieb.md, Abschnitt 2.
TEXT
