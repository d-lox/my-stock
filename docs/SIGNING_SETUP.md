# MyStock Release Signing Setup

Release builds are signed **only** from GitHub Actions environment variables. No keystore, password, or Base64 key is ever committed to git. The same release key must be used for every future update so `com.mystock.app` upgrades in-place without uninstalling or losing Room data.

## 1. Generate a permanent release keystore (once, on your computer)

```bash
keytool -genkeypair -v \
  -keystore mystock-release.jks \
  -alias mystock \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000 \
  -storepass 'CHANGE_ME_STORE_PASSWORD' \
  -keypass 'CHANGE_ME_KEY_PASSWORD' \
  -dname "CN=MyStock, OU=Inventory, O=MyStock, L=India, ST=India, C=IN"
```

Use strong, distinct store and key passwords. **Back up `mystock-release.jks` offline** (e.g. encrypted external drive). If you lose it, Google Play / Android will not allow in-place upgrades with the same `applicationId`.

## 2. Base64-encode the keystore

**Linux:**
```bash
base64 -w 0 mystock-release.jks > mystock-release.b64
```

**macOS:**
```bash
base64 -i mystock-release.jks -o mystock-release.b64
```

**Windows (PowerShell):**
```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("mystock-release.jks")) | Set-Content mystock-release.b64 -NoNewline
```

## 3. Add the 4 GitHub Secrets

Go to **GitHub → `d-lox/my-stock` → Settings → Secrets and variables → Actions → New repository secret** and add:

| Secret name | Value |
| --- | --- |
| `RELEASE_KEYSTORE_BASE64` | Full single-line contents of `mystock-release.b64` |
| `RELEASE_STORE_PASSWORD` | The `-storepass` value |
| `RELEASE_KEY_ALIAS` | `mystock` (or your chosen `-alias`) |
| `RELEASE_KEY_PASSWORD` | The `-keypass` value |

## 4. Build a signed release APK

- Push a tag `v1.0.0` (or run **Actions → MyStock Android Build → Run workflow**).
- The workflow decodes the keystore into `$RUNNER_TEMP` (outside the git checkout), builds signed APK + AAB, deletes the keystore in an `always()` cleanup step, verifies the artifacts with `tools/verify_release.py`, and (for tag builds) publishes a GitHub Release.

## 5. Verify an installed APK signature

```bash
apksigner verify --print-certs app-release.apk
keytool -list -v -keystore mystock-release.jks -alias mystock
```

The SHA-256 certificate fingerprint must match for in-place upgrades.

> Do **not** commit `.jks`, `.keystore`, `.p12`, `keystore.properties`, or Base64 strings. `.gitignore` blocks these extensions.
