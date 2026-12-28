#!/bin/bash
# Runs in the newly installed system at the end of the installation: everything that a node of Andy needs before it joins the others.
set -euo pipefail

cd "$(dirname "$0")"
source ./addresses
node="$(sed 's/^andy-//' /etc/hostname)"
[[ "$node" =~ ^[123]$ ]] || { echo "Unexpected name of the node: $node" >&2; exit 1; }

# The installer sets HOME to / and removes the stick from the package sources only after this script.
export HOME=/root DEBIAN_FRONTEND=noninteractive
sed -i '/^deb cdrom:/d' /etc/apt/sources.list
apt-get install -y gnupg
install -d -m 0755 /etc/apt/keyrings
curl -fsSL --retry 5 https://download.docker.com/linux/debian/gpg -o /etc/apt/keyrings/docker.asc
fingerprint="$(gpg --show-keys --with-colons /etc/apt/keyrings/docker.asc | awk -F: '$1 == "fpr" { print $10; exit }')"
[[ "$fingerprint" == 9DC858229FC7DD38854AE2D88D81803C0EBFCD88 ]] || { echo "The key of Docker is not the expected one: $fingerprint" >&2; exit 1; }
cat > /etc/apt/sources.list.d/docker.sources <<'TEXT'
Types: deb
URIs: https://download.docker.com/linux/debian
Suites: trixie
Components: stable
Signed-By: /etc/apt/keyrings/docker.asc
TEXT
apt-get update
apt-get install -y docker-ce docker-ce-cli containerd.io \
  age awscli curl git jq keepalived nftables openssl systemd-timesyncd unattended-upgrades
systemctl enable docker nftables systemd-timesyncd

# Only with the key; Docker makes this user as powerful as root anyway.
usermod --append --groups docker,sudo andy
echo 'andy ALL=(ALL) NOPASSWD: ALL' > /etc/sudoers.d/andy
chmod 0440 /etc/sudoers.d/andy
install -d -m 0700 -o andy -g andy /home/andy/.ssh
install -m 0600 -o andy -g andy authorized_keys /home/andy/.ssh/authorized_keys
cat > /etc/ssh/sshd_config.d/andy.conf <<'TEXT'
PasswordAuthentication no
KbdInteractiveAuthentication no
PermitRootLogin no
TEXT

systemctl mask sleep.target suspend.target hibernate.target hybrid-sleep.target

# Security updates of Debian every day. Docker is not among them and a new kernel waits for a restart, because only one node may be away.
cat > /etc/apt/apt.conf.d/52andy <<'TEXT'
APT::Periodic::Update-Package-Lists "1";
APT::Periodic::Unattended-Upgrade "1";
#clear Unattended-Upgrade::Origins-Pattern;
Unattended-Upgrade::Origins-Pattern { "origin=Debian,codename=${distro_codename}-security,label=Debian-Security"; };
Unattended-Upgrade::Automatic-Reboot "false";
TEXT

# Protects what runs on the device itself. Ports that Docker publishes do not pass this chain, the router keeps them from the internet.
# Has its own table and never empties the others, because those belong to Docker.
cat > /etc/nftables.conf <<TEXT
#!/usr/sbin/nft -f
table inet andy
delete table inet andy
table inet andy {
  chain input {
    type filter hook input priority filter; policy drop;
    ct state established,related accept
    iifname { "lo", "docker*", "br-*" } accept
    meta l4proto { icmp, ipv6-icmp } accept
    tcp dport { 22, 80, 443 } accept
    ip saddr { $NODE_1, $NODE_2, $NODE_3 } accept
  }
}
TEXT
install -d /etc/systemd/system/nftables.service.d
printf '[Service]\nExecStop=\nExecStop=/usr/sbin/nft delete table inet andy\n' > /etc/systemd/system/nftables.service.d/andy.conf

echo "$node" > /etc/andy-node
