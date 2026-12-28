#!/bin/bash
# Reads and checks usb.env; sourced by build.sh and connect.sh. Has to work with the bash 3.2 of macOS.

fail() { echo "Error: $*" >&2; exit 1; }

is_address() {
  local IFS=. part parts
  [[ "$1" =~ ^[0-9]+\.[0-9]+\.[0-9]+\.[0-9]+$ ]] || return 1
  read -r -a parts <<< "$1"
  for part in "${parts[@]}"; do
    [[ "$part" =~ ^(0|[1-9][0-9]{0,2})$ && "$part" -le 255 ]] || return 1
  done
}

address_number() {
  local IFS=. parts
  read -r -a parts <<< "$1"
  echo $(((parts[0] << 24) + (parts[1] << 16) + (parts[2] << 8) + parts[3]))
}

number_address() { echo "$(($1 >> 24 & 255)).$(($1 >> 16 & 255)).$(($1 >> 8 & 255)).$(($1 & 255))"; }

read_settings() {
  local file="$1" name mask addresses address
  [[ -f "$file" ]] || fail "$file is missing. Copy usb.env.example to usb.env and fill it in."
  # shellcheck disable=SC1090
  source "$file"
  for name in NODE_1 NODE_2 NODE_3 SHARED_ADDRESS GATEWAY DNS; do
    [[ -n "${!name:-}" ]] || fail "$name is not set in $file."
    is_address "${!name}" || fail "$name is not an IPv4 address: ${!name}"
  done
  [[ "${PREFIX_LENGTH:-}" =~ ^[0-9]+$ && "$PREFIX_LENGTH" -ge 8 && "$PREFIX_LENGTH" -le 30 ]] || fail "PREFIX_LENGTH has to be between 8 and 30."
  mask=$((0xffffffff << (32 - PREFIX_LENGTH) & 0xffffffff))
  NETMASK="$(number_address "$mask")"
  for name in NODE_2 NODE_3 SHARED_ADDRESS GATEWAY; do
    [[ $(($(address_number "${!name}") & mask)) -eq $(($(address_number "$NODE_1") & mask)) ]] || fail "$name is in another network than NODE_1."
  done
  addresses="$(for address in "$NODE_1" "$NODE_2" "$NODE_3" "$SHARED_ADDRESS" "$GATEWAY"; do echo "$address"; done | sort | uniq -d)"
  [[ -z "$addresses" ]] || fail "This address is used twice: $addresses"
  [[ "${RELEASE:-}" =~ ^[A-Za-z0-9._-]+$ ]] || fail "RELEASE is not a tag: ${RELEASE:-}"
  [[ -f "${SSH_PUBLIC_KEY:-}" ]] || fail "The public key ${SSH_PUBLIC_KEY:-} does not exist (create one with ssh-keygen -t ed25519)."
  grep -q "PRIVATE KEY" "$SSH_PUBLIC_KEY" && fail "$SSH_PUBLIC_KEY is a PRIVATE key. The file ends with .pub."
  ssh-keygen -l -f "$SSH_PUBLIC_KEY" > /dev/null 2>&1 || fail "$SSH_PUBLIC_KEY is not a public key."
  NODES=("$NODE_1" "$NODE_2" "$NODE_3")
  export NETMASK
}
