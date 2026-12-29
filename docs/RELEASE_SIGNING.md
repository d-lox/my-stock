# Release Signing & GitHub Actions (Upgrade-Safe)

This guide explains how release builds for **My Stock** (`applicationId`: `com.mystock.app`) are signed and how to keep signing **upgrade-safe** across every release.

> **Never commit keystores (`*.jks`, `*.keystore`, `*.p12`), Base64 keystores, `keystore.properties`, or passwords to this repository.** `.gitignore` blocks these patterns, and the generator script refuses to write inside any Git work tree.

---

## 1. Why "Upgrade-Safe" Matters

Android only allows an app update to install over an existing app if **both use the same `applicationId` and the same signing certificate**:

- `applicationId` must stay **`com.mystock.app`** (never change it after publishing).
- Every release APK/AAB must be signed with the **exact same private key** stored in your release keystore.
- If you lose this keystore/passwords and generate a new one, **existing users cannot update** — Android rejects the update with a signature mismatch and they must uninstall (losing local app data) before installing your new build.
- Therefore: **generate the release keystore once, back it up offline, and never regenerate it for future versions.**

Current release certificate (public information, safe to share — not a secret):

- Key alias: `mystock`
- Key algorithm: RSA 4096 (`SHA256withRSA`), validity 10,000 days (until May 2054)
- Format: PKCS12 (`.p12`), which Java/Gradle/Android Studio load natively. When generated on a machine with a working `keytool`, the script creates JKS (`.jks`) instead; CI and Gradle handle both identically.
- Certificate SHA-256 fingerprint:
  `BE:F9:4B:31:ED:F7:8E:4A:22:BD:BC:D6:34:8A:0F:01:CD:B3:05:B7:4E:98:C7:E7:45:06:E4:9F:24:2F:D8:09`

---

## 2. Required GitHub Secrets (Exact Names)

`.github/workflows/android.yml` requires **exactly these 4 repository secrets**:

| Secret name | Exact value to paste |
| --- | --- |
| `RELEASE_KEYSTORE_BASE64` | Single-line Base64 encoding of your release keystore file (`.p12` or `.jks`), with **no** line breaks or spaces. (~5,840 characters for the current keystore; GitHub's per-secret limit is 48 KB.) |
| `RELEASE_STORE_PASSWORD` | The keystore (store) password. |
| `RELEASE_KEY_ALIAS` | `mystock` |
| `RELEASE_KEY_PASSWORD` | The key password. For the current PKCS12 keystore this is the **same** as `RELEASE_STORE_PASSWORD` (PKCS12 requires store and key passwords to match). For a JKS keystore generated with `keytool` it is a separate value. |

### Where to paste them in GitHub

1. Open <https://github.com/d-lox/my-stock/settings/secrets/actions>  
   (or go to **Repository Settings -> Secrets and variables -> Actions**).
2. Click **New repository secret** (do **not** use "Variables" or an "Environment" unless you also configure that environment).
3. For each of the 4 names above, enter the exact name as the **Name**, paste its exact value into **Secret** (no quotes around it), and click **Add secret**.
4. To verify without revealing values, run: `gh secret list -R d-lox/my-stock` — all 4 names should appear.

> **Already uploaded for you:** All 4 secrets have also been set on `d-lox/my-stock` via the GitHub CLI with these exact values. Pasting them again in the web UI with the same values is harmless (it just updates the secret in place).

### Local files holding the exact values (outside the repo)

On this machine, the keystore and exact secret values are stored in **`~/.keystores/`** (`/data/data/com.termux/files/home/.keystores/`), **outside `~/my-stock`**, with `0600` permissions (folder `0700`):

- `~/.keystores/mystock-release.p12` — the release keystore itself. **Back this up offline!**
- `~/.keystores/mystock-release.p12.base64` — exact single-line `RELEASE_KEYSTORE_BASE64` value.
- `~/.keystores/mystock-github-secrets.txt` — exact values of all 4 secrets, ready to copy/paste.
- `~/.keystores/release-env.sh` — shell variables for local release builds.

To view the exact values on this machine:

```bash
cat ~/.keystores/mystock-github-secrets.txt
```

**Strongly recommended:** Also save a copy of `mystock-release.p12` and the passwords in an offline password manager / encrypted USB drive / secure vault. A keystore kept only on one phone is a single point of failure for future updates.

---

## 3. Uploading Secrets via CLI Instead of Pasting (Optional)

Using stdin avoids putting secrets in process command-line arguments:

```bash
REPO="d-lox/my-stock"
printf '%s' "$(cat ~/.keystores/mystock-release.p12.base64)" | gh secret set RELEASE_KEYSTORE_BASE64 -R "$REPO"
printf '%s' "<paste RELEASE_STORE_PASSWORD here>"            | gh secret set RELEASE_STORE_PASSWORD -R "$REPO"
printf '%s' "mystock"                                       | gh secret set RELEASE_KEY_ALIAS -R "$REPO"
printf '%s' "<paste RELEASE_KEY_PASSWORD here>"              | gh secret set RELEASE_KEY_PASSWORD -R "$REPO"
```

Or run the generator with `--set-secrets` (only when creating a brand-new keystore before first publish, never to rotate a published app):

```bash
./scripts/generate-release-keystore.sh --set-secrets --repo d-lox/my-stock
```

---

## 4. Generating a Keystore with the Script

`scripts/generate-release-keystore.sh` creates a strong RSA-4096 key valid for 10,000 days, random 24-character passwords, Base64 output, and the secrets summary file:

```bash
# Default: writes to ~/.keystores (outside the repo). Refuses to overwrite existing files.
./scripts/generate-release-keystore.sh

# Custom output directory / alias / validity:
./scripts/generate-release-keystore.sh --dir "$HOME/.keystores" --alias mystock --validity-days 10000

# Show all options:
./scripts/generate-release-keystore.sh --help
```

Safety behavior:

- **Refuses** to write the keystore, Base64, or secrets files inside any Git repository work tree.
- **Refuses** to overwrite an existing keystore unless `--force` is explicitly given (only use `--force` if the app has **never** been published or installed by users).
- Uses `keytool` (JKS, separate store/key passwords) when `keytool` works; falls back automatically to `openssl` (PKCS12, store/key password shared) on systems where `keytool` is unavailable or cannot run.
- Base64 encoding uses `base64 | tr -d '\n'`, producing one unbroken line.

To base64-encode an existing keystore manually:

```bash
base64 < /path/to/your-release.jks | tr -d '\n' > ~/.keystores/existing.base64
```

---

## 5. How `.github/workflows/android.yml` Uses the Secrets

1. Runs on pushes to `main`, tags `v*`, pull requests to `main`, and manual `workflow_dispatch`.
2. Sets up JDK 17 (Temurin) and Gradle.
3. Checks that all 4 secrets are present:
   - On push / tag / manual runs: **fails fast with a clear error** if any secret is missing.
   - On `pull_request` (e.g. forks where GitHub does not expose secrets): falls back to a debug APK build so PR CI still works.
4. Decodes `RELEASE_KEYSTORE_BASE64` into **`$RUNNER_TEMP/release.keystore`** (outside the checkout directory, never committed, cached, or included in artifacts).
5. Runs `./gradlew --no-daemon clean assembleRelease` with environment variables:
   - `RELEASE_STORE_FILE` (path to decoded temp keystore)
   - `RELEASE_STORE_PASSWORD` (from `secrets.RELEASE_STORE_PASSWORD`)
   - `RELEASE_KEY_ALIAS` (from `secrets.RELEASE_KEY_ALIAS`)
   - `RELEASE_KEY_PASSWORD` (from `secrets.RELEASE_KEY_PASSWORD`)
6. Verifies every release APK with `apksigner verify --verbose --print-certs` (ensures the APK is genuinely signed and shows the signer certificate digest).
7. Uploads the signed APK(s) as the workflow artifact `app-release-signed`.

---

## 6. Required `app/build.gradle` Configuration (`applicationId: com.mystock.app`)

The workflow passes signing values via environment variables, so your Android app module's Gradle file **must read those variables**.

> **Current repo status:** `d-lox/my-stock` currently contains documentation/scripts/workflows only — no Android Gradle module (`app/`, `gradlew`, `settings.gradle`) has been added yet. Once your Android app module is in place, add the signing config below and ensure `applicationId` is `"com.mystock.app"`. Until then, pushing will run the workflow but `./gradlew` will fail because there is no Gradle wrapper/project yet.

### Groovy (`app/build.gradle`)

```groovy
android {
    namespace "com.mystock.app"
    // compileSdk / minSdk / targetSdk: keep your project's values
    compileSdk 34

    defaultConfig {
        applicationId "com.mystock.app"
        minSdk 24
        targetSdk 34
        versionCode 1
        versionName "1.0.0"
    }

    signingConfigs {
        release {
            def keystorePath = System.getenv("RELEASE_STORE_FILE")
            if (keystorePath != null && !keystorePath.isEmpty()) {
                storeFile file(keystorePath)
                storePassword System.getenv("RELEASE_STORE_PASSWORD")
                keyAlias System.getenv("RELEASE_KEY_ALIAS")
                keyPassword System.getenv("RELEASE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            def keystorePath = System.getenv("RELEASE_STORE_FILE")
            if (keystorePath != null && !keystorePath.isEmpty()) {
                signingConfig signingConfigs.findByName("release")
            }
            minifyEnabled false
            proguardFiles getDefaultProguardFile('proguard-android-optimize.txt'), 'proguard-rules.pro'
        }
    }
}
```

### Kotlin DSL (`app/build.gradle.kts`)

```kotlin
android {
    namespace = "com.mystock.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.mystock.app"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"
    }

    val releaseKeystorePath = System.getenv("RELEASE_STORE_FILE")

    signingConfigs {
        create("release") {
            if (!releaseKeystorePath.isNullOrEmpty()) {
                storeFile = file(releaseKeystorePath)
                storePassword = System.getenv("RELEASE_STORE_PASSWORD")
                keyAlias = System.getenv("RELEASE_KEY_ALIAS")
                keyPassword = System.getenv("RELEASE_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            if (!releaseKeystorePath.isNullOrEmpty()) {
                signingConfig = signingConfigs.getByName("release")
            }
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
}
```

Note: Do **not** read passwords from a committed `keystore.properties` or hardcode them in `build.gradle`. Reading from environment variables (CI and local shells) keeps secrets out of git.

---

## 7. Local Signed Release Builds

On this machine, the environment file in `~/.keystores` lets you build locally without typing passwords or putting them in project files:

```bash
cd ~/my-stock
source ~/.keystores/release-env.sh
./gradlew assembleRelease
apksigner verify --verbose --print-certs app/build/outputs/apk/release/app-release.apk
```

Confirm that the printed `Signer #1 certificate SHA-256 digest` matches the fingerprint in Section 1 (`bef94b31edf78e4a...`) — that proves a local build and a GitHub Actions build are signed by the exact same key.

---

## 8. Checklist for Safe Upgrades

- [ ] All 4 secrets exist in **Settings -> Secrets and variables -> Actions** with the exact names in Section 2.
- [ ] `applicationId` is `com.mystock.app` in `app/build.gradle` / `app/build.gradle.kts` and is never changed after publishing.
- [ ] Every release (local or CI) is signed by `mystock` (`RELEASE_KEYSTORE_BASE64`).
- [ ] `apksigner verify --print-certs` shows the same certificate SHA-256 digest on every build.
- [ ] Offline backup of `mystock-release.p12` (or `.jks`) and its password(s) is stored securely outside this repo and outside this phone.
- [ ] No keystore, `*.base64`, `keystore.properties`, or password file is tracked by `git` (verify with `git status` and `git ls-files | grep -E '\.(jks|keystore|p12)$'`, which should return nothing).
