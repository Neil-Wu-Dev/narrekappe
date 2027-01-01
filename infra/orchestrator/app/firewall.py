import logging
import httpx
from .config import FIREWALL_MODE, OPNSENSE_URL, OPNSENSE_KEY, OPNSENSE_SECRET

log = logging.getLogger("orchestrator.firewall")

async def apply_slot_rules(slot_num: int, student_ip: str, target_ip: str) -> list[str]:
    if FIREWALL_MODE != "opnsense":
        log.info("[MOCK FIREWALL] Allow guacd->%s:3389 and %s->%s (slot %d)", student_ip, student_ip, target_ip, slot_num)
        return []

    rule_ids = []
    async with httpx.AsyncClient(base_url=OPNSENSE_URL, auth=(OPNSENSE_KEY, OPNSENSE_SECRET), verify=False, timeout=15.0) as c:
        rules = [
            {
                "rule": {
                    "enabled": "1",
                    "action": "pass",
                    "interface": f"opt{slot_num}",
                    "direction": "in",
                    "ipprotocol": "inet",
                    "protocol": "any",
                    "source_net": student_ip,
                    "destination_net": target_ip,
                    "description": f"narrekappe-slot-{slot_num}-student-to-target",
                }
            }
        ]
        for payload in rules:
            r = await c.post("/api/firewall/filter/addRule", json=payload)
            r.raise_for_status()
            uuid = r.json().get("uuid")
            if uuid:
                rule_ids.append(uuid)
        await c.post("/api/firewall/filter/apply")
    return rule_ids

async def remove_slot_rules(rule_ids: list[str]):
    if FIREWALL_MODE != "opnsense" or not rule_ids:
        log.info("[MOCK FIREWALL] Removed rules %s", rule_ids)
        return
    async with httpx.AsyncClient(base_url=OPNSENSE_URL, auth=(OPNSENSE_KEY, OPNSENSE_SECRET), verify=False, timeout=15.0) as c:
        for uuid in rule_ids:
            await c.post(f"/api/firewall/filter/delRule/{uuid}")
        await c.post("/api/firewall/filter/apply")
