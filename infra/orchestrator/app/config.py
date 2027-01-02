import json
import os

ORCHESTRATOR_API_TOKEN = os.environ["ORCHESTRATOR_API_TOKEN"]
PUBLIC_BASE_URL = os.environ.get("PUBLIC_BASE_URL", "https://192.168.211.38").rstrip("/")

PROXMOX_HOST = os.environ["PROXMOX_HOST"].rstrip("/")
PROXMOX_NODE = os.environ.get("PROXMOX_NODE", "pve11")
PROXMOX_TOKEN_ID = os.environ["PROXMOX_TOKEN_ID"]
PROXMOX_TOKEN_SECRET = os.environ["PROXMOX_TOKEN_SECRET"]
PROXMOX_BRIDGE = os.environ.get("PROXMOX_BRIDGE", "vmbr1")
PROXMOX_STORAGE = os.environ.get("PROXMOX_STORAGE", "local-lvm")
PROXMOX_POOL = os.environ.get("PROXMOX_POOL", "").strip()

KALI_TEMPLATE_VMID = int(os.environ.get("KALI_TEMPLATE_VMID", "9002"))
DEFAULT_TARGET_VMID = int(os.environ.get("DEFAULT_TARGET_VMID", "9100"))
SLOT_COUNT = int(os.environ.get("SLOT_COUNT", "10"))

try:
    TEMPLATE_MAP = json.loads(os.environ.get("TEMPLATE_MAP", "{}"))
except Exception:
    TEMPLATE_MAP = {}

KALI_VM_USER = os.environ.get("KALI_VM_USER", "kali")
KALI_VM_PASS = os.environ.get("KALI_VM_PASS", "kali")
TARGET_VM_USER = os.environ.get("TARGET_VM_USER", "ubuntu")
TARGET_VM_PASS = os.environ.get("TARGET_VM_PASS", "narrekappe")

GUAC_URL = os.environ.get("GUAC_URL", "http://guacamole:8080/guacamole").rstrip("/")
GUAC_ADMIN_USER = os.environ.get("GUAC_ADMIN_USER", "guacadmin")
GUAC_ADMIN_PASS = os.environ.get("GUAC_ADMIN_PASS", "guacadmin")

FIREWALL_MODE = os.environ.get("FIREWALL_MODE", "mock").lower()
OPNSENSE_URL = os.environ.get("OPNSENSE_URL", "https://10.10.1.1").rstrip("/")
OPNSENSE_KEY = os.environ.get("OPNSENSE_KEY", "")
OPNSENSE_SECRET = os.environ.get("OPNSENSE_SECRET", "")

DB_PATH = os.environ.get("ORCHESTRATOR_DB_PATH", "/data/orchestrator.db")
