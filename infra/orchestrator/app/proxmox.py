import asyncio
import socket
import httpx
from .config import (
    PROXMOX_HOST,
    PROXMOX_NODE,
    PROXMOX_TOKEN_ID,
    PROXMOX_TOKEN_SECRET,
    PROXMOX_BRIDGE,
    PROXMOX_STORAGE,
    PROXMOX_POOL,
    DEFAULT_TARGET_VMID,
    TEMPLATE_MAP,
)

def _headers():
    return {"Authorization": f"PVEAPIToken={PROXMOX_TOKEN_ID}={PROXMOX_TOKEN_SECRET}"}

def _client():
    return httpx.AsyncClient(base_url=PROXMOX_HOST, headers=_headers(), verify=False, timeout=30.0)

async def wait_for_task(client: httpx.AsyncClient, upid: str, timeout: int = 180):
    for _ in range(timeout):
        r = await client.get(f"/api2/json/nodes/{PROXMOX_NODE}/tasks/{upid}/status")
        r.raise_for_status()
        data = r.json()["data"]
        if data.get("status") == "stopped":
            exitstatus = data.get("exitstatus", "")
            if exitstatus != "OK":
                raise RuntimeError(f"Proxmox task {upid} failed: {exitstatus}")
            return
        await asyncio.sleep(1)
    raise TimeoutError(f"Proxmox task {upid} timed out")

async def resolve_template_vmid(template_id: str) -> int:
    if template_id in TEMPLATE_MAP:
        return int(TEMPLATE_MAP[template_id])
    if template_id.isdigit():
        return int(template_id)
    async with _client() as c:
        r = await c.get(f"/api2/json/nodes/{PROXMOX_NODE}/qemu")
        r.raise_for_status()
        for vm in r.json().get("data", []):
            if str(vm.get("name", "")).lower() == template_id.lower():
                return int(vm["vmid"])
    return DEFAULT_TARGET_VMID

async def destroy_vm(vmid: int):
    async with _client() as c:
        r = await c.get(f"/api2/json/nodes/{PROXMOX_NODE}/qemu/{vmid}/status/current")
        if r.status_code in (404, 500):
            return
        if r.status_code == 200:
            status = r.json()["data"].get("status")
            if status == "running":
                sr = await c.post(f"/api2/json/nodes/{PROXMOX_NODE}/qemu/{vmid}/status/stop")
                if sr.status_code == 200 and sr.json().get("data"):
                    await wait_for_task(c, sr.json()["data"], timeout=60)
        dr = await c.delete(
            f"/api2/json/nodes/{PROXMOX_NODE}/qemu/{vmid}",
            params={"purge": 1, "destroy-unreferenced-disks": 1},
        )
        if dr.status_code == 200 and dr.json().get("data"):
            await wait_for_task(c, dr.json()["data"], timeout=120)

async def clone_and_start_vm(
    template_vmid: int,
    new_vmid: int,
    name: str,
    vlan_tag: int,
    ip_cidr: str,
    gateway: str,
    ci_user: str,
    ci_pass: str,
):
    await destroy_vm(new_vmid)
    async with _client() as c:
        payload = {"newid": new_vmid, "name": name, "full": 0}
        if PROXMOX_POOL:
            payload["pool"] = PROXMOX_POOL
        r = await c.post(f"/api2/json/nodes/{PROXMOX_NODE}/qemu/{template_vmid}/clone", data=payload)
        if r.status_code != 200:
            payload.pop("pool", None)
            payload["full"] = 1
            r = await c.post(f"/api2/json/nodes/{PROXMOX_NODE}/qemu/{template_vmid}/clone", data=payload)
        r.raise_for_status()
        await wait_for_task(c, r.json()["data"], timeout=180)

        cfg = {
            "net0": f"virtio,bridge={PROXMOX_BRIDGE},tag={vlan_tag}",
            "ipconfig0": f"ip={ip_cidr},gw={gateway}",
            "nameserver": "1.1.1.1 8.8.8.8",
            "ciuser": ci_user,
            "cipassword": ci_pass,
        }
        cr = await c.put(f"/api2/json/nodes/{PROXMOX_NODE}/qemu/{new_vmid}/config", data=cfg)
        cr.raise_for_status()

        sr = await c.post(f"/api2/json/nodes/{PROXMOX_NODE}/qemu/{new_vmid}/status/start")
        sr.raise_for_status()
        await wait_for_task(c, sr.json()["data"], timeout=60)

async def wait_for_tcp(ip: str, port: int, timeout: int = 120):
    for _ in range(timeout):
        try:
            _, writer = await asyncio.wait_for(asyncio.open_connection(ip, port), timeout=2.0)
            writer.close()
            await writer.wait_closed()
            return True
        except Exception:
            await asyncio.sleep(1)
    return False

async def get_vm_metrics(vmid: int) -> tuple[str, int]:
    async with _client() as c:
        r = await c.get(f"/api2/json/nodes/{PROXMOX_NODE}/qemu/{vmid}/status/current")
        if r.status_code != 200:
            return "stopped", 0
        data = r.json().get("data", {})
        raw = data.get("status", "stopped")
        cpu_pct = max(0, min(100, int(round(float(data.get("cpu", 0.0)) * 100))))
        return ("running" if raw == "running" else "stopped"), cpu_pct

async def get_node_metrics() -> dict:
    async with _client() as c:
        r = await c.get(f"/api2/json/nodes/{PROXMOX_NODE}/status")
        r.raise_for_status()
        d = r.json()["data"]
        cpu_pct = max(0, min(100, int(round(float(d.get("cpu", 0.0)) * 100))))
        mem = d.get("memory", {})
        ram_pct = max(0, min(100, int(round(mem.get("used", 0) / max(1, mem.get("total", 1)) * 100))))

        sr = await c.get(f"/api2/json/nodes/{PROXMOX_NODE}/storage/{PROXMOX_STORAGE}/status")
        if sr.status_code == 200:
            sd = sr.json()["data"]
            storage_pct = max(0, min(100, int(round(sd.get("used", 0) / max(1, sd.get("total", 1)) * 100))))
        else:
            rfs = d.get("rootfs", {})
            storage_pct = max(0, min(100, int(round(rfs.get("used", 0) / max(1, rfs.get("total", 1)) * 100))))
        return {"cpu": cpu_pct, "ram": ram_pct, "storage": storage_pct}
