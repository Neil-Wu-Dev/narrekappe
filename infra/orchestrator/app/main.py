import asyncio
import json
import logging
from contextlib import asynccontextmanager
from fastapi import Depends, FastAPI, HTTPException, Security
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer
from pydantic import BaseModel
from . import db, firewall, guacamole, proxmox
from .config import (
    KALI_TEMPLATE_VMID,
    KALI_VM_PASS,
    KALI_VM_USER,
    ORCHESTRATOR_API_TOKEN,
    SLOT_COUNT,
    TARGET_VM_PASS,
    TARGET_VM_USER,
)

logging.basicConfig(level=logging.INFO)
log = logging.getLogger("orchestrator")
security = HTTPBearer(auto_error=False)
_bg_tasks: set[asyncio.Task] = set()

def require_token(creds: HTTPAuthorizationCredentials = Security(security)):
    if not creds or creds.credentials != ORCHESTRATOR_API_TOKEN:
        raise HTTPException(status_code=401, detail="Unauthorized")

@asynccontextmanager
async def lifespan(_: FastAPI):
    db.init_db()
    yield

app = FastAPI(title="Narrekappe Orchestrator", version="1.0.0", lifespan=lifespan)

class StartLabRequest(BaseModel):
    attemptId: str
    studentId: str
    templateId: str

def _spawn(coro):
    t = asyncio.create_task(coro)
    _bg_tasks.add(t)
    t.add_done_callback(_bg_tasks.discard)

async def _provision_task(attempt_id: str, slot_num: int, slot_id: str, template_id: str, student_vmid: int, target_vmid: int):
    student_vlan = 100 + slot_num
    target_vlan = 200 + slot_num
    student_ip = f"10.20.{slot_num}.10"
    target_ip = f"10.30.{slot_num}.2"
    try:
        target_tpl = await proxmox.resolve_template_vmid(template_id)
        await asyncio.gather(
            proxmox.clone_and_start_vm(
                KALI_TEMPLATE_VMID, student_vmid, f"kali-{slot_id}",
                student_vlan, f"{student_ip}/27", f"10.20.{slot_num}.1", KALI_VM_USER, KALI_VM_PASS,
            ),
            proxmox.clone_and_start_vm(
                target_tpl, target_vmid, f"target-{slot_id}",
                target_vlan, f"{target_ip}/29", f"10.30.{slot_num}.1", TARGET_VM_USER, TARGET_VM_PASS,
            ),
        )
        rdp_ok = await proxmox.wait_for_tcp(student_ip, 3389, timeout=120)
        if not rdp_ok:
            raise RuntimeError(f"Student VM {student_ip}:3389 RDP did not become ready in time")

        fw_ids = await firewall.apply_slot_rules(slot_num, student_ip, target_ip)
        conn_id, guac_user, connect_url = await guacamole.create_rdp_session(
            attempt_id, student_ip, KALI_VM_USER, KALI_VM_PASS
        )
        db.update_lab(
            attempt_id,
            lab_status="ready",
            student_status="running",
            target_status="running",
            connect_url=connect_url,
            guac_conn_id=conn_id,
            guac_user=guac_user,
            fw_rule_ids=json.dumps(fw_ids),
        )
    except Exception as exc:
        log.exception("Provisioning failed for %s", attempt_id)
        db.add_alert("proxmox", "provision_error", str(exc), attempt_id=attempt_id, slot_id=slot_id)
        db.update_lab(attempt_id, lab_status="failed", student_status="error", target_status="error")

async def _stop_task(attempt_id: str, lab: dict):
    try:
        await guacamole.delete_rdp_session(lab.get("guac_conn_id"), lab.get("guac_user"))
        fw_ids = json.loads(lab.get("fw_rule_ids") or "[]")
        await firewall.remove_slot_rules(fw_ids)
        await asyncio.gather(
            proxmox.destroy_vm(lab["student_vmid"]),
            proxmox.destroy_vm(lab["target_vmid"]),
        )
        db.update_lab(
            attempt_id,
            lab_status="stopped",
            student_status="stopped",
            target_status="stopped",
            connect_url=None,
            guac_conn_id=None,
            guac_user=None,
            fw_rule_ids="[]",
        )
    except Exception as exc:
        log.exception("Stop failed for %s", attempt_id)
        db.add_alert("proxmox", "cleanup_error", str(exc), attempt_id=attempt_id, slot_id=lab["slot_id"])
        db.update_lab(attempt_id, lab_status="failed")

async def _reset_task(attempt_id: str, lab: dict):
    slot_num = lab["slot_num"]
    slot_id = lab["slot_id"]
    try:
        target_tpl = await proxmox.resolve_template_vmid(lab["template_id"])
        await proxmox.clone_and_start_vm(
            target_tpl, lab["target_vmid"], f"target-{slot_id}",
            200 + slot_num, f"10.30.{slot_num}.2/29", f"10.30.{slot_num}.1", TARGET_VM_USER, TARGET_VM_PASS,
        )
        db.update_lab(attempt_id, lab_status="ready", target_status="running")
    except Exception as exc:
        log.exception("Reset failed for %s", attempt_id)
        db.add_alert("proxmox", "vm_error", str(exc), attempt_id=attempt_id, slot_id=slot_id)
        db.update_lab(attempt_id, lab_status="failed", target_status="error")

@app.get("/health")
def health():
    return {"status": "ok"}

@app.post("/labs", status_code=202, dependencies=[Depends(require_token)])
async def start_lab(req: StartLabRequest):
    existing = db.get_lab(req.attemptId)
    if existing and existing["lab_status"] in ("starting", "ready", "resetting"):
        return {
            "slotId": existing["slot_id"],
            "labStatus": existing["lab_status"],
            "studentVM": {"status": existing["student_status"]},
            "targetVM": {"status": existing["target_status"]},
        }

    slot_num = db.allocate_slot()
    if slot_num is None:
        db.add_alert("orchestrator", "capacity_exhausted", "No free lab slots available", attempt_id=req.attemptId)
        raise HTTPException(status_code=503, detail="No free slots")

    slot_id = f"slot-{slot_num:02d}"
    student_vmid = 300 + slot_num
    target_vmid = 400 + slot_num
    db.upsert_lab({
        "attempt_id": req.attemptId,
        "student_id": req.studentId,
        "template_id": req.templateId,
        "slot_num": slot_num,
        "slot_id": slot_id,
        "lab_status": "starting",
        "student_vmid": student_vmid,
        "target_vmid": target_vmid,
        "student_status": "creating",
        "target_status": "creating",
        "connect_url": None,
        "guac_conn_id": None,
        "guac_user": None,
        "fw_rule_ids": "[]",
    })
    _spawn(_provision_task(req.attemptId, slot_num, slot_id, req.templateId, student_vmid, target_vmid))
    return {
        "slotId": slot_id,
        "labStatus": "starting",
        "studentVM": {"status": "creating"},
        "targetVM": {"status": "creating"},
    }

@app.get("/labs/{attemptId}", dependencies=[Depends(require_token)])
async def connect_lab(attemptId: str):
    lab = db.get_lab(attemptId)
    if not lab:
        raise HTTPException(status_code=404, detail="Lab not found")
    return {
        "labStatus": lab["lab_status"],
        "studentVM": {"status": lab["student_status"]},
        "targetVM": {"status": lab["target_status"]},
        "connectUrl": lab["connect_url"],
    }

@app.post("/labs/{attemptId}/stop", status_code=202, dependencies=[Depends(require_token)])
async def stop_lab(attemptId: str):
    lab = db.get_lab(attemptId)
    if not lab:
        raise HTTPException(status_code=404, detail="Lab not found")
    if lab["lab_status"] in ("stopping", "stopped"):
        return {"labStatus": lab["lab_status"]}
    db.update_lab(attemptId, lab_status="stopping")
    _spawn(_stop_task(attemptId, lab))
    return {"labStatus": "stopping"}

@app.post("/labs/{attemptId}/reset", status_code=202, dependencies=[Depends(require_token)])
async def reset_lab(attemptId: str):
    lab = db.get_lab(attemptId)
    if not lab:
        raise HTTPException(status_code=404, detail="Lab not found")
    db.update_lab(attemptId, lab_status="resetting", target_status="resetting")
    _spawn(_reset_task(attemptId, lab))
    return {"labStatus": "resetting", "targetVM": {"status": "resetting"}}

@app.get("/monitoring", dependencies=[Depends(require_token)])
async def get_monitoring():
    try:
        server = await proxmox.get_node_metrics()
    except Exception as exc:
        db.add_alert("proxmox", "monitoring_error", str(exc))
        server = {"cpu": 0, "ram": 0, "storage": 0}

    active = db.list_active_labs()
    monitored_labs = []
    for lab in active:
        cpu = 0
        s_status = lab["student_status"]
        t_status = lab["target_status"]
        if lab["lab_status"] == "ready":
            try:
                s_status, cpu = await proxmox.get_vm_metrics(lab["student_vmid"])
                t_status, _ = await proxmox.get_vm_metrics(lab["target_vmid"])
            except Exception:
                pass
        monitored_labs.append({
            "attemptId": lab["attempt_id"],
            "slotId": lab["slot_id"],
            "labStatus": lab["lab_status"],
            "studentVM": {"status": s_status, "cpu": cpu},
            "targetVM": {"status": t_status},
        })
    used = len(active)
    return {
        "slots": {"total": SLOT_COUNT, "used": used, "free": max(0, SLOT_COUNT - used)},
        "server": server,
        "labs": monitored_labs,
    }

@app.get("/alerts", dependencies=[Depends(require_token)])
async def get_alerts():
    return {"alerts": db.list_alerts()}
