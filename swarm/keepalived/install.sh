#!/bin/bash
# Sets up keepalived on this node: one address in the home network that always belongs to a node whose Traefik answers.
# It runs on the host and not in the stack, because it has to work whatever Docker does.
#
# Usage on every node (Debian or Ubuntu, as root), always with the same order of the nodes and the same password:
#   swarm/keepalived/install.sh <shared address>/<prefix length> <address of node 1> <address of node 2> <address of node 3>
# Example: swarm/keepalived/install.sh 192.168.1.10/24 192.168.1.11 192.168.1.12 192.168.1.13
# The password (at most 8 characters) is read from the terminal or standard input.
# KEEPALIVED_PRINT=1 prints the configuration instead of installing it.
set -euo pipefail

usage() { sed -n '5,7s/^# //p' "$0" >&2; exit 1; }
[[ $# -eq 4 && "$1" == */* ]] || usage
shared=$1; shift

own=""
number=0
peers=()
for address in "$@"; do
  number=$((number + 1))
  interface="$(ip -o -4 address show | awk -v address="$address" '{split($4, a, "/"); if (a[1] == address) print $2}')"
  if [[ -n "$interface" ]]; then
    own=$address own_interface=$interface own_number=$number
  else
    peers+=("$address")
  fi
done
[[ -n "$own" ]] || { echo "None of the addresses $* belongs to this node." >&2; exit 1; }

[[ ! -t 0 ]] || printf 'Password of the shared address (at most 8 characters, the same on all nodes): ' >&2
IFS= read -rs password || true
[[ "$password" =~ ^[A-Za-z0-9]{1,8}$ ]] || { echo "The password needs 1 to 8 letters or digits." >&2; exit 1; }

configuration="$(cat <<CONFIG
# Written by swarm/keepalived/install.sh.
global_defs {
  enable_script_security
  script_user nobody
}

vrrp_script traefik {
  # Any answer counts, also an error page: the address needs a Traefik, not a certain page.
  script "/usr/bin/curl --silent --insecure --output /dev/null --max-time 2 https://127.0.0.1/"
  interval 2
  fall 2
  rise 2
}

vrrp_instance andy {
  state BACKUP
  # Whoever has the address keeps it when a failed node returns.
  nopreempt
  interface $own_interface
  virtual_router_id 77
  priority $((110 - 10 * own_number))
  advert_int 1
  unicast_src_ip $own
  unicast_peer {
$(printf '    %s\n' "${peers[@]}")
  }
  authentication {
    auth_type PASS
    auth_pass $password
  }
  virtual_ipaddress {
    $shared
  }
  track_script {
    traefik
  }
}
CONFIG
)"

if [[ "${KEEPALIVED_PRINT:-}" == 1 ]]; then
  echo "$configuration"
  exit
fi
apt-get install --yes keepalived curl
(umask 077; echo "$configuration" > /etc/keepalived/keepalived.conf)
systemctl enable keepalived
systemctl restart keepalived
echo "keepalived runs on $own ($own_interface); shared address $shared."
