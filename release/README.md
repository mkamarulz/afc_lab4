# Release APKs

This folder contains the packaged APK for **PY QR Ticket** (teaching demo).

- `py-qr-ticket-debug.apk` — Debug-signed installable APK built directly from the latest project source (includes **Local Demo Mode** enabled by default and **Flask Server Mode** in Settings).

## Automated GitHub Actions Releases

Pushing to `main` or creating a version tag (for example `v1.0.0`) runs `.github/workflows/android-release.yml`:
1. Validates `server/app.py` syntax.
2. Runs `./gradlew :app:testDebugUnitTest`.
3. Builds `release/py-qr-ticket-debug.apk` and uploads it as a workflow artifact.
4. On `v*` tags, attaches `release/*.apk` to a GitHub Release automatically.

To also produce a **signed release APK** (`py-qr-ticket-release.apk`) in GitHub Actions, add these three Repository Secrets under **Settings → Secrets and variables → Actions**:
- `RELEASE_KEYSTORE_BASE64` — base64-encoded contents of your `.jks` upload keystore (alias `upload`)
- `STORE_PASSWORD` — keystore password
- `KEY_PASSWORD` — key password
