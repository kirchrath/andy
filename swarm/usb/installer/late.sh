#!/bin/sh
# Last step of the Debian installer: runs finish.sh in the new system until it succeeds. The installer itself would go on after an
# error and leave a device that nobody can sign in to.
dir="$(dirname "$0")"

until rm -rf /target/root/andy-installer && cp -r "$dir" /target/root/andy-installer && in-target bash /root/andy-installer/finish.sh; do
  sh "$dir/retry.sh"
done
rm -rf /target/root/andy-installer
