# PY QR Ticket

A native Android (Kotlin + Jetpack Compose + Material 3) teaching demo of **ECDSA-signed QR ticketing** on the **MRT Putrajaya Line**, with **Passenger**, **Scanner**, and **Stations** modes.

> **Disclaimer:** This app is strictly for learning and classroom demonstrations. It includes **no real payments**, **no personal data collection**, and **no official transit logos**. All fares are labeled **"Demo fare, not official"**.

---

## Key Features

- **Exact 36 Operating Stations (`app/src/main/assets/stations.json`)**: Lists `PY01 Kwasa Damansara` through `PY41 Putrajaya Sentral` in exact operating order. Intentionally excludes reserved/non-operating codes `PY02`, `PY25`, `PY26`, `PY30`, and `PY35`.
- **Passenger Mode**:
  - Searchable origin and destination station pickers with station code, name, and a swap button.
  - Prevents selecting the same origin and destination.
  - Integer-sen demo fare calculation: **RM1.20 (`120` sen) + RM0.15 (`15` sen) per station travelled**, capped at **RM6.00 (`600` sen)**, measured strictly by **list position** (e.g., `PY24 Chan Sow Lin → PY27 Kuchai` counts as **1 stop = RM1.35**, not 3).
  - Requests signed ticket payloads from the Python Flask mock server (no private key is ever stored in the app).
  - Displays the signed ticket as a high-contrast QR code using **ZXing**, with live 2-hour countdown timer, route names, ticket ID copy, and an expandable payload inspector.
- **Scanner Mode**:
  - Select current gate station (all 36 operating stations) and direction (**Entry** or **Exit**).
  - Live **CameraX + ML Kit** QR scanning with viewfinder reticle and torch toggle.
  - Verifies **SHA256withECDSA (P-256)** signatures offline using only the server's **public key**.
  - Enforces all rules: rejects invalid format, altered signatures/payloads, altered fares, unknown/skipped station codes, expired tickets, wrong stations, exit without prior entry, and already-used ticket IDs—always showing the exact reason.
  - Stores used ticket IDs and a complete scan audit log locally in **Room**.
  - Includes a **Verify Pasted Payload / Tamper Test** sheet for testing raw `PYT1...` ticket strings on an emulator without a webcam.
- **Stations Directory**:
  - Searchable vertical transit-line view of all 36 operating stations, visually calling out the 5 skipped codes (`PY02`, `PY25`, `PY26`, `PY30`, `PY35`).
  - Tap any station to assign it as Passenger Origin, Passenger Destination, or Scanner Gate Station.

---

## Ticket Format & Security Model

```text
PYT1.<base64url_no_pad(canonical_payload_json)>.<base64url_no_pad(der_ecdsa_signature)>
```

Payload fields (alphabetically sorted keys, compact JSON, UTF-8):

```json
{"destination":"PY23","expires_at":1760007200,"fare_sen":435,"issued_at":1760000000,"origin":"PY01","ticket_id":"PY-4A8F12BC90DE"}
```

- **Private key**: Lives exclusively in `server/private_key.pem` on your computer (git-ignored). It is never shipped inside the Android app.
- **Public key**: Fetched from `GET /public-key` or pasted (SPKI Base64 or PEM) inside the app's **Server & Public Key** sheet. The app explicitly rejects any PEM private key input.

---

## Why an Offline Scanner Cannot Detect a Copy Used at Another Gate

An offline scanner validates a ticket using only:
1. The server's ECDSA **public key** (math check: *"Was this ticket genuinely signed?"*), and
2. Its own **local Room database** (state check: *"Has this device seen this ticket ID before?"*).

Because a valid QR code is just static data, **any passenger can screenshot or photograph it**. If the passenger scans the original QR at Gate A and a friend scans the copy at a disconnected Gate B before the two gates synchronize:
- Gate A verifies the valid signature, sees the ticket ID as unused locally, and **allows** entry.
- Gate B verifies the same valid signature, sees the ticket ID as unused in its own separate database, and **also allows** entry.

Real-world transit systems mitigate this by:
- Querying a **central online server/ledger** at every gate in real time,
- Syncing hot blacklists/used-ticket logs rapidly across station controllers, and/or
- Using **short-lived rotating dynamic QR codes** tied to a hardware-backed app instance (though offline double-spending still requires eventual reconciliation or online checks).

---

## Running the Python Flask Mock Server

The mock server is located in `server/app.py`.

```bash
cd server
python3 -m venv .venv
source .venv/bin/activate      # Windows: .venv\Scripts\activate
pip install -r requirements.txt
python app.py
```

On startup, the server prints:
- Your generated public key (`SPKI Base64`)
- Emulator URL: **`http://10.0.2.2:5000`**
- Detected LAN URL for real phones: **`http://<YOUR_COMPUTER_LAN_IP>:5000`**

### API Endpoints
- `GET /health` — Server status, station count (`36`), and signing algorithm.
- `GET /stations` — Exact 36 operating stations list.
- `GET /public-key` — ECDSA P-256 public key in PEM and SPKI Base64 formats.
- `POST /issue-ticket` — Validates `{ "origin": "PY01", "destination": "PY23", "fare_sen": 435 }`, computes authoritative integer-sen demo fare, signs payload, and returns `qr_content`.

---

## Testing With Emulator vs Two Real Phones

- **Android Emulator**: Leave the server URL as `http://10.0.2.2:5000` (the emulator's special alias for your computer's `localhost`).
- **Real Phone(s)**: Connect your computer and phone(s) to the same Wi-Fi network, allow inbound TCP port `5000` in your computer's firewall if needed, and enter `http://<YOUR_COMPUTER_LAN_IP>:5000` inside **Settings (gear icon) → Flask Mock Server URL**.
- **Best Demo Setup — Two Phones**:
  1. On **both** phones, open Settings and configure your computer's LAN IP.
  2. On Phone B (**Scanner**), tap **Fetch Public Key from Server**.
  3. On Phone A (**Passenger**), select stations (e.g. `PY24` → `PY27`) and tap **Issue Signed QR Ticket**.
  4. Set Phone B to **PY24 / Entry Gate** and scan Phone A's QR → **ALLOW: Entry Allowed**.
  5. Scan again at **PY24 / Entry Gate** → **REJECT: Already Used**.
  6. Switch Phone B to **PY27 / Exit Gate** and scan → **ALLOW: Exit Allowed**.
  7. Try scanning again at **PY27 / Exit Gate** → **REJECT: Already Used**.

> **Note on HTTP:** `network_security_config.xml` permits HTTP cleartext traffic strictly so classroom demos can reach `http://10.0.2.2:5000` or a local LAN IP. Production transit apps must always enforce HTTPS/TLS.

---

## Running Unit Tests

```bash
./gradlew :app:testDebugUnitTest
```

Unit tests cover:
- `FareCalculatorTest`: 36-station validation, gap-crossing list distances (`PY01→PY03`, `PY24→PY27`, `PY29→PY31`, `PY34→PY36`), symmetry, RM6.00 cap, same/unknown station rejection, RM formatting.
- `TicketValidatorTest`: real ECDSA P-256 signing/verification, valid Entry/Exit lifecycle, tampered payload & untrusted signer rejection, expiry, unknown/skipped stations, altered fare rejection, missing public key handling, and refusal of PEM private keys.
- `ExampleRobolectricTest`: verifies `app_name` and exact 36-station ordering from `assets/stations.json`.
