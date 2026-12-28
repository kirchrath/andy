#!/bin/bash
# Runs in the container of build.sh: downloads the Debian installer, checks it and adds the files in /build/files.
#   remaster <debian version> <sha256> <name of the result>
set -euo pipefail

version=$1 sha256=$2 result=$3
iso="debian-$version-amd64-netinst.iso"
cd /build

if ! echo "$sha256  $iso" | sha256sum --check --status 2> /dev/null; then
  echo "Downloading $iso ..."
  # A version leaves the first address once the next one is released.
  for directory in release/$version archive/$version; do
    if curl --fail --silent --show-error --location --output "$iso.part" "https://cdimage.debian.org/cdimage/$directory/amd64/iso-cd/$iso"; then break; fi
  done
  echo "$sha256  $iso.part" | sha256sum --check --quiet || { echo "The download does not have the expected checksum." >&2; exit 1; }
  mv "$iso.part" "$iso"
fi

rm -f "$result"
xorriso -report_about WARNING -indev "$iso" -outdev "$result" -boot_image any replay \
  -map files/andy /andy \
  -map files/grub.cfg /boot/grub/grub.cfg \
  -map files/isolinux.cfg /isolinux/isolinux.cfg
