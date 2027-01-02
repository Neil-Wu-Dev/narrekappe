import os
import sqlite3
import threading
import uuid
from datetime import datetime, timezone
from typing import Optional
from .config import DB_PATH, SLOT_COUNT

_lock = threading.RLock()

def _conn():
    os.makedirs(os.path.dirname(DB_PATH), exist_ok=True)
    c = sqlite3.connect(DB_PATH, check_same_thread=False)
    c.row_factory = sqlite3.Row
    return c

def init_db():
    with _lock, _conn() as c:
        c.execute("""
            CREATE TABLE IF NOT EXISTS labs (
                attempt_id TEXT PRIMARY KEY,
                student_id TEXT NOT NULL,
                template_id TEXT NOT NULL,
                slot_num INTEGER NOT NULL,
                slot_id TEXT NOT NULL,
                lab_status TEXT NOT NULL,
                student_vmid INTEGER NOT NULL,
                target_vmid INTEGER NOT NULL,
                student_status TEXT NOT NULL,
                target_status TEXT NOT NULL,
                connect_url TEXT,
                guac_conn_id TEXT,
                guac_user TEXT,
                fw_rule_ids TEXT,
                updated_at TEXT NOT NULL
            )
        """)
        c.execute("""
            CREATE TABLE IF NOT EXISTS alerts (
                alert_id TEXT PRIMARY KEY,
                attempt_id TEXT,
                slot_id TEXT,
                source TEXT NOT NULL,
                type TEXT NOT NULL,
                message TEXT NOT NULL,
                created_at TEXT NOT NULL
            )
        """)
        c.commit()

def now_iso() -> str:
    return datetime.now(timezone.utc).isoformat()

def get_lab(attempt_id: str) -> Optional[dict]:
    with _lock, _conn() as c:
        row = c.execute("SELECT * FROM labs WHERE attempt_id = ?", (attempt_id,)).fetchone()
        return dict(row) if row else None

def list_active_labs() -> list[dict]:
    with _lock, _conn() as c:
        rows = c.execute(
            "SELECT * FROM labs WHERE lab_status != 'stopped' ORDER BY slot_num ASC"
        ).fetchall()
        return [dict(r) for r in rows]

def allocate_slot() -> Optional[int]:
    with _lock, _conn() as c:
        rows = c.execute(
            "SELECT slot_num FROM labs WHERE lab_status != 'stopped'"
        ).fetchall()
        used = {r["slot_num"] for r in rows}
        for n in range(1, SLOT_COUNT + 1):
            if n not in used:
                return n
        return None

def upsert_lab(data: dict):
    data["updated_at"] = now_iso()
    cols = ", ".join(data.keys())
    placeholders = ", ".join("?" for _ in data)
    updates = ", ".join(f"{k}=excluded.{k}" for k in data.keys() if k != "attempt_id")
    with _lock, _conn() as c:
        c.execute(
            f"INSERT INTO labs ({cols}) VALUES ({placeholders}) "
            f"ON CONFLICT(attempt_id) DO UPDATE SET {updates}",
            list(data.values()),
        )
        c.commit()

def update_lab(attempt_id: str, **fields):
    fields["updated_at"] = now_iso()
    sets = ", ".join(f"{k} = ?" for k in fields)
    with _lock, _conn() as c:
        c.execute(f"UPDATE labs SET {sets} WHERE attempt_id = ?", [*fields.values(), attempt_id])
        c.commit()

def add_alert(source: str, type_: str, message: str, attempt_id: Optional[str] = None, slot_id: Optional[str] = None):
    alert_id = f"alert-{uuid.uuid4().hex[:8]}"
    with _lock, _conn() as c:
        c.execute(
            "INSERT INTO alerts (alert_id, attempt_id, slot_id, source, type, message, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
            (alert_id, attempt_id, slot_id, source, type_, message, now_iso()),
        )
        c.commit()

def list_alerts(limit: int = 50) -> list[dict]:
    with _lock, _conn() as c:
        rows = c.execute(
            "SELECT alert_id AS alertId, attempt_id AS attemptId, slot_id AS slotId, source, type, message FROM alerts ORDER BY created_at DESC LIMIT ?",
            (limit,),
        ).fetchall()
        return [dict(r) for r in rows]
