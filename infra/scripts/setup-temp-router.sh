#!/usr/bin/env bash
set -euo pipefail
WAN_IF="${1:-ens18}"
TRUNK_IF="${2:-ens19}"

echo "net.ipv4.ip_forward = 1" | sudo tee /etc/sysctl.d/99-router.conf >/dev/null
sudo sysctl --system >/dev/null

NETPLAN_FILE="/etc/netplan/60-vlans.yaml"
{
  echo "network:"
  echo "  version: 2"
  echo "  ethernets:"
  echo "    ${TRUNK_IF}:"
  echo "      dhcp4: false"
  echo "      dhcp6: false"
  echo "  vlans:"
  echo "    ${TRUNK_IF}.10:"
  echo "      id: 10"
  echo "      link: ${TRUNK_IF}"
  echo "      addresses: [10.10.0.1/24]"
  echo "    ${TRUNK_IF}.20:"
  echo "      id: 20"
  echo "      link: ${TRUNK_IF}"
  echo "      addresses: [10.10.1.1/24]"
  for i in $(seq 1 10); do
    echo "    ${TRUNK_IF}.$((100 + i)):"
    echo "      id: $((100 + i))"
    echo "      link: ${TRUNK_IF}"
    echo "      addresses: [10.20.${i}.1/27]"
    echo "    ${TRUNK_IF}.$((200 + i)):"
    echo "      id: $((200 + i))"
    echo "      link: ${TRUNK_IF}"
    echo "      addresses: [10.30.${i}.1/29]"
  done
} | sudo tee "$NETPLAN_FILE" >/dev/null

sudo chmod 600 "$NETPLAN_FILE"
sudo netplan apply

sudo apt-get update -y
sudo apt-get install -y nftables qemu-guest-agent
sudo systemctl enable --now qemu-guest-agent

cat <<NFT | sudo tee /etc/nftables.conf >/dev/null
#!/usr/sbin/nft -f
flush ruleset
table ip nat {
    chain prerouting {
        type nat hook prerouting priority dstnat; policy accept;
        iifname "${WAN_IF}" tcp dport { 80, 443 } dnat to 10.10.1.10
        iifname "${WAN_IF}" tcp dport 2222 dnat to 10.10.1.10:22
    }
    chain postrouting {
        type nat hook postrouting priority srcnat; policy accept;
        oifname "${WAN_IF}" masquerade
    }
}
table inet filter {
    chain forward {
        type filter hook forward priority filter; policy accept;
    }
}
NFT

sudo systemctl enable --now nftables
sudo nft -f /etc/nftables.conf
