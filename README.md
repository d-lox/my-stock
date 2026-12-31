# MyStock — मेरा स्टॉक • दुकान और गोदाम

Offline-first inventory management app for Indian shopkeepers and wholesalers managing stock across multiple shops and godowns. Built with Kotlin, Jetpack Compose (Material 3), Room SQLite, CameraX + ML Kit, with a deterministic Rust core and pure-Kotlin fallback.

## What works in v1

- Hindi-first onboarding (Language → Owner Account + PIN → Business + Starter Catalog → Shops & Godowns).
- Live per-location and combined totals (`sealed bundles × multiplier + loose units`).
- Offline QR/barcode scanner with torch, single/continuous modes, unknown-code binding, and one-tap stock actions.
- Atomic transfers, bundle unrolling, stock adjustments, PIN-protected overrides, and immutable audit log.
- WhatsApp-ready shortage list export, JSON/CSV backup & restore via SAF and Share sheet.
- Shop profile & shareable visiting card, Cash/UPI drawer ledger, Udhar/Dues ledger, Coming Soon interest tracker.
- Clean stock Android Material 3 design (light/dark/system) with adaptive vector launcher icon.

## Build the APK (no coding knowledge needed)

1. Push to `main` (or open Actions → **MyStock Android Build** → run the workflow).
2. Wait for the `Build Debug APK` job to finish.
3. Open the workflow run → **Artifacts** → download `MyStock-debug-apk` → unzip to get `app-debug.apk`.
4. Install `app-debug.apk` on your Android phone.

Signed release APKs are built on `v*` tags or manual workflow dispatch **only after** the 4 signing secrets are configured — see [docs/SIGNING_SETUP.md](docs/SIGNING_SETUP.md).

## Repository layout

- `app/` — Android application (Kotlin + Compose + Room)
- `rust-core/` — `mystock_core` native Rust crate (JNI)
- `tools/` — Python 3 schema, catalog, and release verification scripts
- `.github/workflows/android.yml` — automated APK/AAB CI
- [ARCHITECTURE.md](ARCHITECTURE.md) — schema & backup contract
