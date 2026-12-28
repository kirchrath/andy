#!/bin/sh
# Runs in the Debian installer before the partitioning: finds the internal disk and asks once before it is erased.
# Stops when there is not exactly one, so that it never has to guess.
. /usr/share/debconf/confmodule
debconf-loadtemplate andy /cdrom/andy/andy.templates

# ANDY_SYS is only set by the test.
internal_disks() {
  for disk in "${ANDY_SYS:-/sys}"/block/*; do
    name="${disk##*/}"
    case "$name" in
      sd* | nvme* | mmcblk* | vd*) ;;
      *) continue ;;
    esac
    case "$name" in *boot* | *rpmb*) continue ;; esac
    [ "$(cat "$disk/removable")" = 0 ] || continue
    [ "$(cat "$disk/size")" -gt 0 ] || continue
    case "$(readlink -f "$disk/device")" in */usb*) continue ;; esac
    echo "$name"
  done
}

stop() {
  db_subst "$1" DISKS "$2"
  db_fset "$1" seen false
  db_input critical "$1" || true
  db_go || true
  poweroff -f
  # Nothing may go on while the device switches itself off.
  while true; do sleep 60; done
}

disks="$(internal_disks)"
# shellcheck disable=SC2086
set -- $disks
[ $# -eq 1 ] || stop andy/wrong_disks "${*:-keines}"

model="$(cat "/sys/block/$1/device/model" 2> /dev/null | tr -s ' ' | sed 's, *$,,')"
size="$(($(cat "/sys/block/$1/size") / 2000000))"
db_subst andy/erase DISK "/dev/$1, ${model:-ohne Namen}, $size GB"
db_subst andy/erase NODE "$(hostname)"
db_fset andy/erase seen false
db_input critical andy/erase || true
db_go || true
db_get andy/erase
[ "$RET" = true ] || stop andy/stopped "$1"

db_set partman-auto/disk "/dev/$1"
db_set grub-installer/bootdev "/dev/$1"
