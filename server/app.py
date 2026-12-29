"""
PY QR Ticket — Teaching Demo Mock Server (Flask + ECDSA P-256)

Holds the ECDSA private key on the server (never inside the Android app),
validates station codes against the exact 36 operating MRT Putrajaya Line
stations, verifies the demo fare in integer sen by list position, and signs
a compact canonical JSON ticket payload with SHA256withECDSA (DER).

Run steps:
  1. cd server
  2. python3 -m venv .venv && source .venv/bin/activate   (Windows: .venv\\Scripts\\activate)
  3. pip install -r requirements.txt
  4. python app.py

Emulator reaches this server at:  http://10.0.2.2:5000
Real phone reaches this server at: http://<YOUR_COMPUTER_LAN_IP>:5000
"""

from __future__ import annotations

import base64
import json
import os
import socket
import time
import uuid
from pathlib import Path

from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import ec
from flask import Flask, jsonify, request

BASE_DIR = Path(__file__).resolve().parent
PRIVATE_KEY_PATH = BASE_DIR / "private_key.pem"
STATIONS_JSON_PATH = BASE_DIR.parent / "app" / "src" / "main" / "assets" / "stations.json"

BASE_FARE_SEN = 120       # RM1.20
PER_STATION_SEN = 15      # RM0.15 per station travelled (by list position)
MAX_FARE_SEN = 600        # RM6.00 cap
TICKET_TTL_SECONDS = 7200 # 2 hours
ENVELOPE_PREFIX = "PYT1"

FALLBACK_STATIONS = [
    {"code": "PY01", "name": "Kwasa Damansara"},
    {"code": "PY03", "name": "Kampung Selamat"},
    {"code": "PY04", "name": "Sungai Buloh"},
    {"code": "PY05", "name": "Damansara Damai"},
    {"code": "PY06", "name": "Sri Damansara Barat"},
    {"code": "PY07", "name": "Sri Damansara Sentral"},
    {"code": "PY08", "name": "Sri Damansara Timur"},
    {"code": "PY09", "name": "Metro Prima"},
    {"code": "PY10", "name": "Kepong Baru"},
    {"code": "PY11", "name": "Jinjang"},
    {"code": "PY12", "name": "Sri Delima"},
    {"code": "PY13", "name": "Kampung Batu"},
    {"code": "PY14", "name": "Kentonmen"},
    {"code": "PY15", "name": "Jalan Ipoh"},
    {"code": "PY16", "name": "Sentul Barat"},
    {"code": "PY17", "name": "Titiwangsa"},
    {"code": "PY18", "name": "Hospital Kuala Lumpur"},
    {"code": "PY19", "name": "Raja Uda"},
    {"code": "PY20", "name": "Ampang Park"},
    {"code": "PY21", "name": "Persiaran KLCC"},
    {"code": "PY22", "name": "Conlay"},
    {"code": "PY23", "name": "Tun Razak Exchange"},
    {"code": "PY24", "name": "Chan Sow Lin"},
    {"code": "PY27", "name": "Kuchai"},
    {"code": "PY28", "name": "Taman Naga Emas"},
    {"code": "PY29", "name": "Sungai Besi"},
    {"code": "PY31", "name": "Serdang Raya Utara"},
    {"code": "PY32", "name": "Serdang Raya Selatan"},
    {"code": "PY33", "name": "Serdang Jaya"},
    {"code": "PY34", "name": "UPM"},
    {"code": "PY36", "name": "Taman Equine"},
    {"code": "PY37", "name": "Putra Permai"},
    {"code": "PY38", "name": "16 Sierra"},
    {"code": "PY39", "name": "Cyberjaya Utara"},
    {"code": "PY40", "name": "Cyberjaya City Centre"},
    {"code": "PY41", "name": "Putrajaya Sentral"},
]


def load_stations() -> list[dict[str, str]]:
    if STATIONS_JSON_PATH.exists():
        data = json.loads(STATIONS_JSON_PATH.read_text(encoding="utf-8"))
        if isinstance(data, list) and len(data) == 36:
            return data
    return FALLBACK_STATIONS


STATIONS = load_stations()
STATION_INDEX = {s["code"]: idx for idx, s in enumerate(STATIONS)}


def b64url_encode(raw: bytes) -> str:
    return base64.urlsafe_b64encode(raw).rstrip(b"=").decode("ascii")


def load_or_create_private_key() -> ec.EllipticCurvePrivateKey:
    """
    Loads the ECDSA P-256 private key from private_key.pem, or generates a fresh
    demo key pair on first run. NEVER copy private_key.pem into the Android app.
    """
    if PRIVATE_KEY_PATH.exists():
        pem_bytes = PRIVATE_KEY_PATH.read_bytes()
        key = serialization.load_pem_private_key(pem_bytes, password=None)
        if not isinstance(key, ec.EllipticCurvePrivateKey):
            raise ValueError("Existing private_key.pem is not an EC private key.")
        return key

    key = ec.generate_private_key(ec.SECP256R1())
    pem_bytes = key.private_bytes(
        encoding=serialization.Encoding.PEM,
        format=serialization.PrivateFormat.PKCS8,
        encryption_algorithm=serialization.NoEncryption(),
    )
    PRIVATE_KEY_PATH.write_bytes(pem_bytes)
    try:
        os.chmod(PRIVATE_KEY_PATH, 0o600)
    except OSError:
        pass
    return key


def compute_fare_sen(origin_code: str, destination_code: str) -> tuple[int, int]:
    """
    Computes (stops_travelled, fare_sen) using list position — NOT code number.
    Formula: min(600, 120 + 15 * abs(dest_index - origin_index))
    """
    origin_idx = STATION_INDEX[origin_code]
    dest_idx = STATION_INDEX[destination_code]
    stops = abs(dest_idx - origin_idx)
    fare_sen = min(MAX_FARE_SEN, BASE_FARE_SEN + PER_STATION_SEN * stops)
    return stops, fare_sen


def detect_lan_ip() -> str:
    try:
        with socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as s:
            s.connect(("8.8.8.8", 80))
            return s.getsockname()[0]
    except OSError:
        return "YOUR_COMPUTER_IP"


PRIVATE_KEY = load_or_create_private_key()
PUBLIC_KEY = PRIVATE_KEY.public_key()
PUBLIC_KEY_PEM = PUBLIC_KEY.public_bytes(
    encoding=serialization.Encoding.PEM,
    format=serialization.PublicFormat.SubjectPublicKeyInfo,
).decode("ascii")
PUBLIC_KEY_SPKI_B64 = base64.b64encode(
    PUBLIC_KEY.public_bytes(
        encoding=serialization.Encoding.DER,
        format=serialization.PublicFormat.SubjectPublicKeyInfo,
    )
).decode("ascii")

app = Flask(__name__)


@app.get("/health")
def health():
    return jsonify({
        "status": "ok",
        "service": "py-qr-ticket-mock-server",
        "station_count": len(STATIONS),
        "algorithm": "SHA256withECDSA",
        "curve": "P-256",
        "disclaimer": "Demo server for teaching only — no real payments or official fares.",
    })


@app.get("/stations")
def stations():
    return jsonify({"stations": STATIONS})


@app.get("/public-key")
def public_key():
    return jsonify({
        "algorithm": "SHA256withECDSA",
        "curve": "secp256r1 (P-256)",
        "public_key_pem": PUBLIC_KEY_PEM,
        "public_key_spki_b64": PUBLIC_KEY_SPKI_B64,
    })


@app.post("/issue-ticket")
def issue_ticket():
    body = request.get_json(silent=True)
    if not isinstance(body, dict):
        return jsonify({"error": "invalid_json", "message": "Request body must be a JSON object."}), 400

    origin = str(body.get("origin", "")).strip().upper()
    destination = str(body.get("destination", "")).strip().upper()
    submitted_fare = body.get("fare_sen")

    if origin not in STATION_INDEX:
        return jsonify({
            "error": "unknown_origin",
            "message": f"Unknown origin station code: {origin or '(empty)'}",
        }), 400

    if destination not in STATION_INDEX:
        return jsonify({
            "error": "unknown_destination",
            "message": f"Unknown destination station code: {destination or '(empty)'}",
        }), 400

    if origin == destination:
        return jsonify({
            "error": "same_station",
            "message": "Origin and destination cannot be the same station.",
        }), 400

    stops, expected_fare_sen = compute_fare_sen(origin, destination)

    if submitted_fare is not None:
        if not isinstance(submitted_fare, int) or isinstance(submitted_fare, bool):
            return jsonify({
                "error": "invalid_fare_type",
                "message": "fare_sen must be an integer value in sen.",
            }), 400
        if submitted_fare != expected_fare_sen:
            return jsonify({
                "error": "fare_mismatch",
                "message": (
                    f"Submitted fare ({submitted_fare} sen) does not match "
                    f"computed demo fare ({expected_fare_sen} sen for {stops} stops)."
                ),
            }), 400

    now = int(time.time())
    expires_at = now + TICKET_TTL_SECONDS
    ticket_id = f"PY-{uuid.uuid4().hex[:12].upper()}"

    payload = {
        "destination": destination,
        "expires_at": expires_at,
        "fare_sen": expected_fare_sen,
        "issued_at": now,
        "origin": origin,
        "ticket_id": ticket_id,
    }

    # Canonical UTF-8 JSON bytes signed directly by ECDSA P-256 SHA-256
    canonical_bytes = json.dumps(payload, sort_keys=True, separators=(",", ":")).encode("utf-8")
    signature_der = PRIVATE_KEY.sign(canonical_bytes, ec.ECDSA(hashes.SHA256()))

    payload_b64 = b64url_encode(canonical_bytes)
    signature_b64 = b64url_encode(signature_der)
    qr_content = f"{ENVELOPE_PREFIX}.{payload_b64}.{signature_b64}"

    return jsonify({
        "algorithm": "SHA256withECDSA",
        "curve": "P-256",
        "stops": stops,
        "fare_label": "Demo fare, not official",
        "payload": payload,
        "payload_b64": payload_b64,
        "signature_b64": signature_b64,
        "qr_content": qr_content,
    }), 201


if __name__ == "__main__":
    host = os.environ.get("HOST", "0.0.0.0")
    port = int(os.environ.get("PORT", "5000"))
    lan_ip = detect_lan_ip()
    print("=" * 68)
    print("PY QR Ticket — Flask Mock Signing Server (Teaching Demo Only)")
    print(f"Loaded stations : {len(STATIONS)} (exact operating Putrajaya Line list)")
    print(f"Private key file: {PRIVATE_KEY_PATH}  (NEVER put in the Android app)")
    print(f"Emulator URL    : http://10.0.2.2:{port}")
    print(f"LAN Phone URL   : http://{lan_ip}:{port}")
    print("-" * 68)
    print("Public Key (SPKI Base64) — paste into Scanner Settings or tap Fetch:")
    print(PUBLIC_KEY_SPKI_B64)
    print("=" * 68)
    # debug=False keeps the dev server safe on local networks
    app.run(host=host, port=port, debug=False)
