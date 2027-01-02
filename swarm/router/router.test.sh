#!/bin/bash
# Tests the settings and the generated configuration of the router (no Docker and no download needed).
# Not covered: OpenWrt itself, see swarm/AGENTS.md.
set -euo pipefail

cd "$(dirname "$0")"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT

check() { eval "$1" || { echo "FAILED: $2" >&2; [[ ! -f "$work/out.log" ]] || tail -5 "$work/out.log" >&2; exit 1; }; }

mkdir -p "$work/swarm/usb" "$work/swarm/router" "$work/bin"
cp ../usb/settings.sh "$work/swarm/usb/"
cp -R build.sh files "$work/swarm/router/"
router="$work/swarm/router"
# Instead of building an image the stub keeps the files that would go into it.
cat > "$work/bin/docker" <<STUB
#!/bin/sh
[ "\$1" = run ] || exit 0
echo "\$@" > "$work/run"
rm -rf "$work/image" && cp -R "$router/build/files" "$work/image"
: > "$router/build/out/openwrt-rpi-3-squashfs-factory.img.gz"
STUB
chmod +x "$work/bin/docker"
ssh-keygen -q -t ed25519 -N '' -f "$work/key"

# settings <changed line>...: writes complete settings, later lines win
settings() {
  printf '%s\n' NODE_1=192.168.77.11 NODE_2=192.168.77.12 NODE_3=192.168.77.13 SHARED_ADDRESS=192.168.77.10 PREFIX_LENGTH=24 \
    GATEWAY=192.168.77.1 DNS=192.168.77.1 "SSH_PUBLIC_KEY=$work/key.pub" RELEASE=v1.0.0 "$@" > "$work/swarm/usb/usb.env"
  printf '%s\n' DOMAIN=andy.example.org WIFI_NAME=Andy WIFI_PASSWORD=long-enough-1 "$@" > "$router/router.env"
}
build() { PATH="$work/bin:$PATH" "$BASH" "$router/build.sh" > "$work/out.log" 2>&1; }

settings
rm "$router/router.env"
check '! build && grep -q "router.env is missing" "$work/out.log"' "missing settings"
for wrong in DOMAIN= DOMAIN=andy DOMAIN=a/b.org "WIFI_NAME=\"a'b\"" WIFI_PASSWORD=short "WIFI_PASSWORD='with spaces in it'" PREFIX_LENGTH=23 \
  DNS=192.168.77.2 MOBILE_MAC=12:34 MOBILE_MAC=aa:bb:cc:dd:ee:fg NODE_2=192.168.77.100 SHARED_ADDRESS=192.168.77.199 NODE_2=192.168.77.1; do
  settings "$wrong"
  check '! build && grep -q "^Error: " "$work/out.log" && [[ ! -e "$work/run" ]]' "refuses $wrong"
done
settings NODE_1=10.1.1.11 NODE_2=10.1.1.12 NODE_3=10.1.1.13 SHARED_ADDRESS=10.1.1.10 GATEWAY=10.1.1.1 DNS=10.1.1.1
check '! build && grep -q "192.168" "$work/out.log"' "refuses the networks of Docker"

settings
check 'build && [[ -f "$router/build/andy-router.img.gz" ]]' "build with complete settings"
check '! grep -rq "@[A-Z_]*@" "$work/image"' "every placeholder is replaced"
check 'grep -q "192.168.77.1/24" "$work/image/etc/config/network"' "address of the router"
check 'grep -q "/admin.andy.example.org/192.168.77.10" "$work/image/etc/config/dhcp"' "name of the administration"
check 'grep -q "key .long-enough-1" "$work/image/etc/config/wireless"' "password of the Wi-Fi"
check 'cmp -s "$work/key.pub" "$work/image/etc/dropbear/authorized_keys" && ! grep -rq "PRIVATE KEY" "$work/image"' "only the public key"
check '[[ -x "$work/image/etc/init.d/andy-names" ]]' "the start service can run"
check '! grep -q long-enough-1 "$work/run" "$work/out.log"' "the password is not shown"

check '[[ -z "$(cat "$work/image/etc/andy-mobile-mac")" ]]' "no mobile connection"
settings MOBILE_MAC=AA-BB-CC-00-11-22
check 'build && [[ "$(cat "$work/image/etc/andy-mobile-mac")" == aa:bb:cc:00:11:22 ]]' "address of the mobile adapter"

settings WIFI_PASSWORD=
check 'build' "build without password"
password="$(sed -n 's/^WIFI_PASSWORD=//p' "$router/router.env" | tail -1)"
check '[[ ${#password} -eq 20 ]] && grep -q "key .$password" "$work/image/etc/config/wireless"' "a password is created"
check 'build && grep -q "key .$password" "$work/image/etc/config/wireless"' "the next image has the same password"

# port <name> <bus> <driver> [address]: a network port of the test; prints the name it gets
sys="$work/sys"
port() {
  mkdir -p "$sys/class/net/$1" "$sys/devices/$2/$1" "$sys/drivers/$3"
  ln -s "$sys/devices/$2/$1" "$sys/class/net/$1/device"
  ln -s "$sys/drivers/$3" "$sys/devices/$2/$1/driver"
  printf '#!/bin/sh\n[ "$4" = name ] && echo "$5" > "%s/name"\nexit 0\n' "$work" > "$work/bin/ip"
  chmod +x "$work/bin/ip"
  echo "$1" > "$work/name"
  echo "${4:-aa:bb:cc:00:00:01}" > "$sys/class/net/$1/address"
  echo aa:bb:cc:00:11:22 > "$work/mobile-mac"
  sed -e "s#/sys/class#$sys/class#g" -e "s#/etc/andy-mobile-mac#$work/mobile-mac#" files/etc/hotplug.d/net/10-andy-names > "$work/names"
  ACTION=add DEVICENAME="$1" PATH="$work/bin:$PATH" sh "$work/names"
  cat "$work/name"
}
check '[[ "$(port eth0 soc/usb1/1-1 smsc95xx)" == lan0 ]]' "built-in port of the Model B"
check '[[ "$(port eth1 soc/usb1/1-2 lan78xx)" == lan0 ]]' "built-in port of the Model B+"
check '[[ "$(port eth2 soc/usb1/1-3 r8152)" == wan0 ]]' "USB adapter"
check '[[ "$(port eth3 soc/usb1/1-4 r8152 aa:bb:cc:00:11:22)" == mobile0 ]]' "USB adapter of the mobile router"
check '[[ "$(port phy0-ap0 soc/mmc1 brcmfmac)" == phy0-ap0 ]]' "the Wi-Fi keeps its name"

# uplink <online|down>...: runs andy-uplink against one answer of the main connection per round and prints what it did
uplink() {
  printf '%s\n' "$@" > "$work/rounds"
  rm -rf "$work/names.d" "$work/log"
  : > "$work/log"
  : > "$work/messages"
  cat > "$work/uplink" <<STUB
gateway_of_mobile="${MOBILE_GATEWAY-192.168.8.1}"
network_flush_cache() { :; }
network_get_gateway() { gateway="\$gateway_of_mobile"; [ -n "\$gateway" ]; }
ping() { [ "\$(head -n 1 "$work/rounds")" = online ]; }
ip() { echo "route \$2" >> "$work/log"; }
logger() { echo "\$3" >> "$work/messages"; }
restart() { if [ -f "$work/names.d/mobile.conf" ]; then echo block; else echo allow; fi >> "$work/log"; }
sleep() { echo "-" >> "$work/log"; sed 1d "$work/rounds" > "$work/rest"; cat "$work/rest" > "$work/rounds"; [ -s "$work/rounds" ] || exit 0; }
STUB
  sed -e '/network.sh$/d' -e "s#/tmp/andy-dnsmasq.d#$work/names.d#" -e 's#/etc/init.d/dnsmasq restart#restart#' files/usr/sbin/andy-uplink >> "$work/uplink"
  sh "$work/uplink"
  tr '\n' ' ' < "$work/log"
}
down3="down down down"
online6="online online online online online online"
# shellcheck disable=SC2086
{
check '[[ "$(uplink online down down online down down)" == "route del - - - - - - " ]]' "short failures change nothing"
check '[[ "$(uplink $down3 down)" == "route del - - block route replace - route replace - " ]]' "the third failure switches, names are blocked first"
check '[[ "$(MOBILE_GATEWAY= uplink $down3 down)" == "route del - - - - " && ! -s "$work/messages" ]]' "no switch without the mobile router"
check '[[ "$(uplink $down3 online down $online6)" == *"route replace - route del allow - " ]]' "back after six successes"
check '[[ "$(uplink $down3 online online online online online down)" != *allow* ]]' "not back before"
}
check 'grep -A12 "Mobile internet for the nodes" "$work/image/etc/config/firewall" | grep -c "192.168.77.1[123]" | grep -qx 3' "only the nodes use the mobile connection"
# adapters <vendor> <product>: runs andy-adapters for two rounds and prints how often it switched the mode
adapters() {
  rm -rf "$work/usb" && mkdir -p "$work/usb/1-1" "$work/usb/1-1:1.0"
  echo "$1" > "$work/usb/1-1/idVendor"
  echo "$2" > "$work/usb/1-1/idProduct"
  {
    printf 'logger() { :; }\nusbmode() { echo "$*"; }\nsleep() { [ -z "$again" ] || exit 0; again=1; }\nagain=\n'
    sed "s#/sys/bus/usb/devices#$work/usb#" files/usr/sbin/andy-adapters
  } > "$work/adapters"
  sh "$work/adapters" | grep -cx -- -s || true
}
check '[[ "$(adapters 2357 0600)" == 2 ]]' "the adapter in the mode of a CD drive is switched until it works"
check '[[ "$(adapters 2357 0601)" == 0 && "$(adapters 0bda 8153)" == 0 ]]' "other adapters are left alone"
check 'grep -q "usb-modeswitch" "$work/run"' "the image contains the program for it"
echo "router.test.sh passed"
