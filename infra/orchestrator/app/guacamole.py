import base64
import secrets
import httpx
from .config import GUAC_URL, GUAC_ADMIN_USER, GUAC_ADMIN_PASS, PUBLIC_BASE_URL

async def _admin_token(c: httpx.AsyncClient) -> str:
    r = await c.post("/api/tokens", data={"username": GUAC_ADMIN_USER, "password": GUAC_ADMIN_PASS})
    r.raise_for_status()
    return r.json()["authToken"]

async def create_rdp_session(attempt_id: str, student_ip: str, kali_user: str, kali_pass: str) -> tuple[str, str, str]:
    safe = "".join(ch if ch.isalnum() else "_" for ch in attempt_id)[:32]
    guac_user = f"lab_{safe}"
    guac_pass = secrets.token_urlsafe(18)

    async with httpx.AsyncClient(base_url=GUAC_URL, timeout=15.0) as c:
        admin_tok = await _admin_token(c)

        # Delete old user if leftover from retry
        await c.delete(f"/api/session/data/postgresql/users/{guac_user}", params={"token": admin_tok})

        ur = await c.post(
            "/api/session/data/postgresql/users",
            params={"token": admin_tok},
            json={"username": guac_user, "password": guac_pass, "attributes": {}},
        )
        ur.raise_for_status()

        cr = await c.post(
            "/api/session/data/postgresql/connections",
            params={"token": admin_tok},
            json={
                "parentIdentifier": "ROOT",
                "name": f"Lab {attempt_id}",
                "protocol": "rdp",
                "parameters": {
                    "hostname": student_ip,
                    "port": "3389",
                    "username": kali_user,
                    "password": kali_pass,
                    "ignore-cert": "true",
                    "security": "any",
                    "resize-method": "display-update",
                },
                "attributes": {"max-connections": "2", "max-connections-per-user": "2"},
            },
        )
        cr.raise_for_status()
        conn_id = str(cr.json()["identifier"])

        pr = await c.patch(
            f"/api/session/data/postgresql/users/{guac_user}/permissions",
            params={"token": admin_tok},
            json=[{"op": "add", "path": f"/connectionPermissions/{conn_id}", "value": "READ"}],
        )
        pr.raise_for_status()

        tr = await c.post("/api/tokens", data={"username": guac_user, "password": guac_pass})
        tr.raise_for_status()
        student_tok = tr.json()["authToken"]

    encoded_id = base64.b64encode(f"{conn_id}\x00c\x00postgresql".encode()).decode()
    connect_url = f"{PUBLIC_BASE_URL}/guacamole/#/client/{encoded_id}?token={student_tok}"
    return conn_id, guac_user, connect_url

async def delete_rdp_session(conn_id: str | None, guac_user: str | None):
    if not conn_id and not guac_user:
        return
    async with httpx.AsyncClient(base_url=GUAC_URL, timeout=15.0) as c:
        try:
            admin_tok = await _admin_token(c)
            if conn_id:
                await c.delete(f"/api/session/data/postgresql/connections/{conn_id}", params={"token": admin_tok})
            if guac_user:
                await c.delete(f"/api/session/data/postgresql/users/{guac_user}", params={"token": admin_tok})
        except Exception:
            pass
