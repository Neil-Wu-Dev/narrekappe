# Narrekappe Proxmox Infrastructure

Everything required to run Narrekappe Academy on Proxmox (`pve11`) with isolated per-student VLANs, Apache Guacamole browser desktop access, and an Orchestrator implementing `contracts/orchestrator-api.yaml`.

## Architecture Overview

| Component | VMID / Location | Network | Purpose |
|---|---|---|---|
| **temp-router** *(temporary until OPNsense)* | VM `198` | `vmbr0` (VLAN `211`) + `vmbr1` (trunk) | Temporary NAT/gateway routing until OPNsense replaces it |
| **narrekappe-services** | VM `200` (`10.10.1.10/24`) | `vmbr1` (VLAN `20`) | Runs Caddy HTTPS, Portal (`backend` + `frontend` + `postgres`), Guacamole, and Orchestrator |
| **kali-template** | Template `9002` | `vmbr1` (tagged `101..110` on clone) | Attacker VM (`xrdp` + `cloud-init` + `qemu-guest-agent`) |
| **target-sqli-v2** | Template `9101` | `vmbr1` (tagged `201..210` on clone) | Vulnerable Flask SQLi Notes target (`cloud-init` + `qemu-guest-agent`) |

### VLAN & Subnet Plan (`vmbr1` trunk)

| Zone | VLAN Tag on `vmbr1` | Subnet | Gateway IP |
|---|---|---|---|
| **MGMT** | `10` | `10.10.0.0/24` | `10.10.0.1` |
| **SERVICES** | `20` | `10.10.1.0/24` | `10.10.1.1` |
| **STUDENT slot `x` (`1..10`)** | `100 + x` (`101..110`) | `10.20.x.0/27` | `10.20.x.1` *(VM = `10.20.x.10`)* |
| **TARGET slot `x` (`1..10`)** | `200 + x` (`201..210`) | `10.30.x.0/29` | `10.30.x.1` *(VM = `10.30.x.2`)* |

---

## Live Environment Access

- **Narrekappe Portal (HTTPS):** `https://192.168.211.38` *(Infralab VPN required; accept self-signed cert warning)*
- **SSH into `services` VM (`10.10.1.10`):** `ssh -p 2222 services@192.168.211.38`
- **Practical Assignments:** Create/publish an assignment in Admin -> Assignment Management with Template ID **`9101`**.
- **Testing the Target (`slot-01`):** In Kali, open `http://10.30.1.2` and try SQL injection (`admin' --`) to read the admin flag.

## Redeploying the `SERVICES` Stack

1. Copy `.env.example` to `.env` and fill in passwords + Proxmox API token (`PROXMOX_TOKEN_ID`, `PROXMOX_TOKEN_SECRET`).
2. Generate internal TLS certs: `./scripts/gen-certs.sh`
3. Start all containers: `docker compose up -d --build`

---

## OPNsense Cutover Checklist (For the Firewall Team)

When OPNsense is ready to replace `temp-router` (`198`):

1. **OPNsense Interfaces on Proxmox:**
   - **WAN:** `vmbr0`, VLAN Tag `211` *(e.g. `192.168.211.105/24`, gateway `192.168.211.1`)*.
   - **Internal Trunk:** `vmbr1`, no VLAN tag; create VLAN interfaces matching the table above (`10`, `20`, `101..110`, `201..210`) with gateway IPs `10.10.0.1`, `10.10.1.1`, `10.20.x.1`, `10.30.x.1`.
2. **Required Firewall / NAT Rules:**
   - Port forward **WAN TCP `443` (and `80`) -> `10.10.1.10`**.
   - Allow **`10.10.1.10` (`SERVICES`) -> `10.20.x.10:3389`** *(Guacamole RDP to student Kali VMs)*.
   - Allow **`10.10.1.10` (`SERVICES`) -> `192.168.211.9:8006`** *(Orchestrator -> Proxmox API)*.
   - Default-deny between all zones, plus per-slot allow rules (`10.20.x.10 -> 10.30.x.2`) managed manually or via OPNsense API (`orchestrator/app/firewall.py` — verify `opt{slot_num}` interface names match OPNsense's assigned `opt` numbers).
3. **Switch Over:**
   - Power off `temp-router` (`198`) and power on OPNsense.
   - In `infra/.env` on VM `200`, set `PUBLIC_BASE_URL=https://192.168.211.105` (or your domain), `FIREWALL_MODE=opnsense`, `OPNSENSE_KEY`, and `OPNSENSE_SECRET`.
   - Restart Orchestrator: `cd ~/narrekappe/infra && docker compose up -d orchestrator`
