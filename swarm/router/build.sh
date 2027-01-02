#!/bin/bash
# Builds the image of the SD card that turns a Raspberry Pi 3 into the router of Andy's network: OpenWrt with all settings. The
# built-in port leads to the switch, a USB network adapter to the router of the internet connection, whichever that is, and
# optionally a second adapter to a mobile router that takes over when the connection fails.
# Needs only Docker; runs on macOS (also Apple silicon) and Linux.
#
#   swarm/router/build.sh
#
# Settings: swarm/router/router.env (see router.env.example) and swarm/usb/usb.env. Result: swarm/router/build/andy-router.img.gz
set -euo pipefail

cd "$(dirname "$0")"
# shellcheck source=swarm/usb/settings.sh
source ../usb/settings.sh

# OpenWrt 25.12.7
image_builder=openwrt/imagebuilder@sha256:1670565ca3e6fd7c06cd9d4b54d7fd6051aa1f9d95a79149f841747f7273accf
# Drivers of the common USB network adapters (Realtek, ASIX and those that follow the standard).
packages="kmod-usb-net-rtl8152 kmod-usb-net-asix kmod-usb-net-asix-ax88179 kmod-usb-net-cdc-ether kmod-usb-net-cdc-ncm usb-modeswitch"

read_settings ../usb/usb.env
[[ "$PREFIX_LENGTH" == 24 ]] || fail "The router needs PREFIX_LENGTH=24 in usb.env."
[[ "$GATEWAY" == 192.168.* ]] || fail "GATEWAY has to begin with 192.168., the networks inside of Docker use the other private ranges."
[[ "$DNS" == "$GATEWAY" ]] || fail "DNS has to be the router as well (GATEWAY) in usb.env."
for address in "${NODES[@]}" "$SHARED_ADDRESS"; do
  last="${address##*.}"
  [[ "$last" -lt 100 || "$last" -gt 199 ]] || fail "$address is in the range that the router gives to other devices (.100 to .199)."
done

[[ -f router.env ]] || fail "router.env is missing. Copy router.env.example to router.env and fill it in."
chmod 600 router.env
# shellcheck disable=SC1091
source ./router.env
[[ "${DOMAIN:-}" =~ ^[a-z0-9-]+(\.[a-z0-9-]+)+$ ]] || fail "DOMAIN is not a domain: ${DOMAIN:-}"
[[ "${WIFI_NAME:-}" =~ ^[A-Za-z0-9._-]{1,32}$ ]] || fail "WIFI_NAME needs 1 to 32 letters, digits, dots, dashes or underscores."
[[ -z "${WIFI_PASSWORD:-}" || "$WIFI_PASSWORD" =~ ^[A-Za-z0-9._-]{12,63}$ ]] ||
  fail "WIFI_PASSWORD needs 12 to 63 letters, digits, dots, dashes or underscores."

MOBILE_MAC="$(tr 'A-F-' 'a-f:' <<< "${MOBILE_MAC:-}")"
[[ -z "$MOBILE_MAC" || "$MOBILE_MAC" =~ ^([0-9a-f]{2}:){5}[0-9a-f]{2}$ ]] || fail "MOBILE_MAC is not a MAC address: $MOBILE_MAC"

command -v docker > /dev/null || fail "Docker is missing."
docker info > /dev/null 2>&1 || fail "Docker is not running."

if [[ -z "${WIFI_PASSWORD:-}" ]]; then
  WIFI_PASSWORD="$(openssl rand -hex 10)"
  printf '\n# Created by build.sh\nWIFI_PASSWORD=%s\n' "$WIFI_PASSWORD" >> router.env
fi

# The files and the image contain the password of the Wi-Fi.
umask 077
rm -rf build
mkdir -p build/out
cp -R files build/files
for file in build/files/etc/config/*; do
  sed -e "s/@GATEWAY@/$GATEWAY/" -e "s/@SHARED_ADDRESS@/$SHARED_ADDRESS/" -e "s/@DOMAIN@/$DOMAIN/" \
    -e "s/@NODE_1@/${NODES[0]}/" -e "s/@NODE_2@/${NODES[1]}/" -e "s/@NODE_3@/${NODES[2]}/" \
    -e "s/@WIFI_NAME@/$WIFI_NAME/" -e "s/@WIFI_PASSWORD@/$WIFI_PASSWORD/" "$file" > build/new
  cat build/new > "$file"
done
rm build/new
echo "$MOBILE_MAC" > build/files/etc/andy-mobile-mac
mkdir -p build/files/etc/dropbear
cp "$SSH_PUBLIC_KEY" build/files/etc/dropbear/authorized_keys
find build/files -type d -exec chmod 755 {} +
chmod 600 build/files/etc/config/* build/files/etc/dropbear/authorized_keys

docker run --rm --platform linux/amd64 --user root --volume "$PWD/build:/andy" "$image_builder" \
  sh -c "make image PROFILE=rpi-3 PACKAGES='$packages' FILES=/andy/files BIN_DIR=/andy/out && chown -R $(id -u):$(id -g) /andy/out" \
  > build/build.log 2>&1 || { tail -20 build/build.log >&2; fail "The image could not be built, see swarm/router/build/build.log."; }
mv build/out/*-rpi-3-squashfs-factory.img.gz build/andy-router.img.gz
rm -rf build/out build/files

echo
echo "Built: $PWD/build/andy-router.img.gz"
echo "Wi-Fi: $WIFI_NAME, the password is in swarm/router/router.env"
echo "How to write it to an SD card: docs/router.md"
