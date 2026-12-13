
import os
import secrets
from threading import Lock
import time

from fastapi import FastAPI, HTTPException, Depends, BackgroundTasks
from fastapi.security import HTTPBearer, HTTPAuthorizationCredentials
from pydantic import BaseModel
from dotenv import load_dotenv

load_dotenv()

app = FastAPI(title="Narrekappe Orchestrator", version="1.0.0")

API_TOKEN = os.environ["ORCHESTRATOR_API_TOKEN"]

security = HTTPBearer(auto_error=False)

labs = {}
alerts = []
lock = Lock()

SLOT_ID = "slot-01"


# Simulate VM provisioning
def provision_lab(attempt_id: str):
    time.sleep(5)

    with lock:
        lab = labs.get(attempt_id)

        if lab is None or lab["labStatus"] != "starting":
            return

        lab["labStatus"] = "ready"
        lab["studentVM"]["status"] = "running"
        lab["targetVM"]["status"] = "running"


# Simulate VM cleanup
def cleanup_lab(attempt_id: str):
    time.sleep(3)

    with lock:
        lab = labs.get(attempt_id)

        if lab is None or lab["labStatus"] != "stopping":
            return

        lab["labStatus"] = "stopped"
        lab["studentVM"]["status"] = "stopped"
        lab["targetVM"]["status"] = "stopped"
        lab["connectUrl"] = None


# Authentication
def authenticate(
    credentials: HTTPAuthorizationCredentials = Depends(security)
):
    if credentials is None or not secrets.compare_digest(
        credentials.credentials, API_TOKEN
    ):
        raise HTTPException(
            status_code=401,
            detail="Unauthorized"
        )


# Request model
class StartLabRequest(BaseModel):
    attemptId: str
    studentId: str
    templateId: str


# Start lab
@app.post("/labs", status_code=202,
          dependencies=[Depends(authenticate)])
def start_lab(
    request: StartLabRequest,
    background_tasks: BackgroundTasks
):

    with lock:
        if request.attemptId in labs:
            lab = labs[request.attemptId]

            if (
                lab["studentId"] != request.studentId
                or lab["templateId"] != request.templateId
            ):
                raise HTTPException(409, "Attempt ID conflict")

            return {
                "slotId": lab["slotId"],
                "labStatus": lab["labStatus"],
                "studentVM": lab["studentVM"],
                "targetVM": lab["targetVM"]
            }

        if any(
            lab["labStatus"] != "stopped"
            for lab in labs.values()
        ):
            raise HTTPException(409, "No available lab slots")

        labs[request.attemptId] = {
            "studentId": request.studentId,
            "templateId": request.templateId,
            "slotId": SLOT_ID,
            "labStatus": "starting",
            "studentVM": {"status": "creating"},
            "targetVM": {"status": "creating"},
            "connectUrl": None
        }

        background_tasks.add_task(provision_lab, request.attemptId)

        return {
            "slotId": SLOT_ID,
            "labStatus": "starting",
            "studentVM": {"status": "creating"},
            "targetVM": {"status": "creating"}
        }


# Get lab status
@app.get("/labs/{attemptId}",
         dependencies=[Depends(authenticate)])
def get_lab(attemptId: str):

    with lock:
        if attemptId not in labs:
            raise HTTPException(404, "Lab not found")

        lab = labs[attemptId]

        return {
            "labStatus": lab["labStatus"],
            "studentVM": lab["studentVM"],
            "targetVM": lab["targetVM"],
            "connectUrl": lab["connectUrl"]
        }



# Stop lab
@app.post("/labs/{attemptId}/stop", status_code=202,
          dependencies=[Depends(authenticate)])
def stop_lab(attemptId: str, background_tasks: BackgroundTasks):

    with lock:
        if attemptId not in labs:
            raise HTTPException(404, "Lab not found")

        lab = labs[attemptId]

        if lab["labStatus"] in ("stopping", "stopped"):
            return {"labStatus": lab["labStatus"]}

        lab["labStatus"] = "stopping"
        lab["connectUrl"] = None

        background_tasks.add_task(cleanup_lab, attemptId)

        return {"labStatus": "stopping"}



# Reset lab - not implemented yet
@app.post("/labs/{attemptId}/reset",
          dependencies=[Depends(authenticate)])
def reset_lab(attemptId: str):

    raise HTTPException(501, "Reset not implemented")


# Infrastructure monitoring - mock data
@app.get("/monitoring",
         dependencies=[Depends(authenticate)])
def monitoring():

    with lock:
        active_labs = []

        for attempt_id, lab in labs.items():

            if lab["labStatus"] == "stopped":
                continue

            active_labs.append({
                "attemptId": attempt_id,
                "slotId": lab["slotId"],
                "labStatus": lab["labStatus"],
                "studentVM": {
                    "status": lab["studentVM"]["status"],
                    "cpu": 0
                },
                "targetVM": lab["targetVM"]
            })

        used = len(active_labs)

        return {
            "slots": {
                "total": 1,
                "used": used,
                "free": 1 - used
            },
            "server": {
                "cpu": 0,
                "ram": 0,
                "storage": 0
            },
            "labs": active_labs
        }


# Infrastructure alerts
@app.get("/alerts",
         dependencies=[Depends(authenticate)])
def get_alerts():

    return {"alerts": alerts}
