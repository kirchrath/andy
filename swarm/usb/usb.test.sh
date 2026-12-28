#!/bin/bash
# Tests the settings, the start menus and the search for the internal disk of the USB stick (no Docker and no download needed).
# Not covered: the installation itself, see swarm/AGENTS.md.
set -euo pipefail

cd "$(dirname "$0")"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT

check() { eval "$1" || { echo "FAILED: $2" >&2; exit 1; }; }

mkdir "$work/usb" "$work/bin"
cp -r build.sh settings.sh Dockerfile remaster.sh installer "$work/usb/"
printf '#!/bin/sh\necho "$@" >> "%s/calls"\n' "$work" > "$work/bin/docker"
chmod +x "$work/bin/docker"
ssh-keygen -q -t ed25519 -N '' -f "$work/key"

# settings <changed line>...: writes a complete usb.env, later lines win
settings() {
  printf '%s\n' NODE_1=192.168.1.11 NODE_2=192.168.1.12 NODE_3=192.168.1.13 SHARED_ADDRESS=192.168.1.10 PREFIX_LENGTH=24 \
    GATEWAY=192.168.1.1 DNS=192.168.1.1 "SSH_PUBLIC_KEY=$work/key.pub" RELEASE=v1.0.0 "$@" > "$work/usb/usb.env"
}
build() { PATH="$work/bin:$PATH" "$work/usb/build.sh" > "$work/out.log" 2>&1; }

check '! build && grep -q "usb.env is missing" "$work/out.log"' "missing settings"
for wrong in NODE_2= NODE_2=192.168.1.256 NODE_2=192.168.2.12 NODE_2=192.168.1.011 GATEWAY=router SHARED_ADDRESS=192.168.1.12 PREFIX_LENGTH=33 \
  "SSH_PUBLIC_KEY=$work/key" "SSH_PUBLIC_KEY=$work/none" "RELEASE='a b'"; do
  settings "$wrong"
  check '! build && grep -q "^Error: " "$work/out.log"' "refuses $wrong"
  check '[[ ! -e "$work/calls" ]] || ! grep -q "^run" "$work/calls"' "no image with $wrong"
done
settings PREFIX_LENGTH=23
check 'build' "build with complete settings"
files="$work/usb/build/files"
for menu in grub.cfg isolinux.cfg; do
  for number in 1 2 3; do
    check '[[ "$(grep -c "hostname=andy-$number .*get_ipaddress=192.168.1.1$number .*get_netmask=255.255.254.0 .*get_gateway=192.168.1.1 " "$files/$menu")" == 1 ]]' "node $number in $menu"
  done
done
check 'grep -q "^set timeout=-1" "$files/grub.cfg" && grep -q "^timeout 0" "$files/isolinux.cfg"' "a stick that stays in the device does not install"
check 'cmp -s "$work/key.pub" "$files/andy/authorized_keys" && ! grep -rq "PRIVATE KEY" "$files"' "only the public key"

# disk <name> <removable> <bus>: a disk of the test
sys="$work/sys"
disk() {
  mkdir -p "$sys/block/$1" "$sys/devices/$3/$1"
  echo "$2" > "$sys/block/$1/removable"
  echo 1000 > "$sys/block/$1/size"
  ln -s "$sys/devices/$3/$1" "$sys/block/$1/device"
}
found() { ANDY_SYS="$sys" sh -c "$(sed -n '/^internal_disks() {/,/^}/p' installer/disk.sh); internal_disks" | xargs; }
disk loop0 0 virtual
disk sr0 1 pci0/ata2
disk sda 0 pci0/usb1/1-1
disk sdb 1 pci0/usb1/1-2
check '[[ -z "$(found)" ]]' "sticks are no internal disks"
disk nvme0n1 0 pci0/nvme
check '[[ "$(found)" == nvme0n1 ]]' "one internal disk"
disk sdc 0 pci0/ata1
check '[[ "$(found)" == "nvme0n1 sdc" ]]' "two internal disks"

echo "usb: all checks passed."
