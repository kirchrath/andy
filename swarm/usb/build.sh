#!/bin/bash
# Builds the image of the USB stick that installs a node of Andy: the Debian installer with all answers. In its start menu you choose
# the number of the node; before it erases the disk it asks once. Needs only Docker; runs on macOS (also Apple silicon) and Linux.
#
#   swarm/usb/build.sh
#
# Settings: swarm/usb/usb.env (see usb.env.example). Result: swarm/usb/build/andy-usb.iso
set -euo pipefail

cd "$(dirname "$0")"
# shellcheck source=swarm/usb/settings.sh
source ./settings.sh

debian_version=13.8.0
debian_sha256=3770c7a54890f7574a68a8b402e553806a81d6bccfb379554caad3a9a857931e

read_settings usb.env
command -v docker > /dev/null || fail "Docker is missing."
docker info > /dev/null 2>&1 || fail "Docker is not running."

rm -rf build/files
mkdir -p build/files/andy
cp installer/* build/files/andy/
cp "$SSH_PUBLIC_KEY" build/files/andy/authorized_keys
cat > build/files/andy/addresses <<TEXT
NODE_1=$NODE_1
NODE_2=$NODE_2
NODE_3=$NODE_3
TEXT

# What the installer asks before it has read the stick stands on the kernel line.
kernel_line() {
  echo "auto=true priority=critical preseed/file=/cdrom/andy/preseed.cfg locale=de_DE.UTF-8 keymap=de hostname=andy-$1 domain=" \
    "netcfg/disable_autoconfig=true netcfg/get_ipaddress=$2 netcfg/get_netmask=$NETMASK netcfg/get_gateway=$GATEWAY" \
    "netcfg/get_nameservers=$DNS netcfg/confirm_static=true"
}

{
  # Without a time limit: a stick that was left in the device must not install it again.
  echo 'set timeout=-1'
  echo 'if loadfont $prefix/font.pf2; then set gfxmode=auto; insmod all_video; insmod gfxterm; terminal_output gfxterm; fi'
  number=0
  for address in "${NODES[@]}"; do
    number=$((number + 1))
    echo "menuentry 'Andy: Knoten $number installieren ($address)' {"
    echo "  linux /install.amd/vmlinuz $(kernel_line $number "$address") --- quiet"
    echo "  initrd /install.amd/initrd.gz"
    echo "}"
  done
  echo "menuentry 'Rettungsmodus' {"
  echo "  linux /install.amd/vmlinuz rescue/enable=true locale=de_DE.UTF-8 keymap=de --- quiet"
  echo "  initrd /install.amd/initrd.gz"
  echo "}"
  echo "menuentry 'Ausschalten' { halt }"
} > build/files/grub.cfg

{
  echo 'path'
  echo 'default vesamenu.c32'
  echo 'prompt 0'
  echo 'timeout 0'
  echo 'menu title Andy'
  number=0
  for address in "${NODES[@]}"; do
    number=$((number + 1))
    echo "label node$number"
    echo "  menu label Knoten $number installieren ($address)"
    echo "  kernel /install.amd/vmlinuz"
    echo "  append initrd=/install.amd/initrd.gz $(kernel_line $number "$address") --- quiet"
  done
  echo 'label rescue'
  echo '  menu label Rettungsmodus'
  echo '  kernel /install.amd/vmlinuz'
  echo '  append initrd=/install.amd/initrd.gz rescue/enable=true locale=de_DE.UTF-8 keymap=de --- quiet'
} > build/files/isolinux.cfg

docker build --quiet --tag andy-usb-builder . > /dev/null
docker run --rm --volume "$PWD/build:/build" andy-usb-builder "$debian_version" "$debian_sha256" andy-usb.iso

echo
echo "Built: $PWD/build/andy-usb.iso"
echo "How to write it to a stick: docs/usb-stick.md"
