# MyStock Architecture Contract

`applicationId = "com.mystock.app"` is **permanent**. Room database name is `mystock.db` and `version = 1` with `exportSchema = true` (schema JSON at `app/schemas/com.mystock.app.data.db.MyStockDatabase/1.json`). Production code never calls `fallbackToDestructiveMigration()`; explicit `Migration` objects live in `data/db/Migrations.kt`.

## Core math contract

`CoreBridge` is the single entry point for deterministic math:
- If `mystock_core` JNI `.so` loads, `NativeCore` calls Rust (`rust-core/src/lib.rs`).
- Otherwise `CoreMathEngine` (pure Kotlin) executes byte-for-byte identical logic.

Both implementations agree on:
- `totalUnits(multiplier, sealedBundles, looseUnits) = sealedBundles * multiplier + looseUnits`
- `decomposeUnits(total, multiplier) = (total / multiplier, total % multiplier)`
- `validateTransfer(...) -> 0 OK | 1 INSUFFICIENT | 2 INVALID_ARGS`
- `normalizeSku`, EAN-8/12/13 checksum validation, fast-mover and dead-stock heuristics.

## Room tables (11)

`businesses`, `locations`, `categories`, `products`, `stock_balances`, `stock_movements`, `money_entries`, `due_parties`, `shop_profile`, `feature_interest`, `app_prefs`.

Notes:
- `businesses.pinSalt` stores the random salt for the salted SHA-256 `ownerPinHash`. Plain PINs are never stored.
- `stock_balances` has a unique index on `(productId, locationId, rolledState)` where `rolledState ∈ {NONE, ROLLED, UNROLLED}`.
- `stock_movements` is append-only. Product deletion is a soft deactivation (`products.isActive = false`) preceded by an `AUDIT_FIX` movement so the audit trail is never destroyed.
- Money is always integer paise (`amountPaise`, `balancePaise`), formatted as `₹` using `MoneyFormatter`.

## Atomic DAO transactions

`StockDao.transferStock`, `StockDao.unrollBundle`, `StockDao.adjustStock`, `StockDao.createProductWithOpeningStock`, and `StockDao.deleteProductSafely` are `@Transaction` and always write exactly one corresponding `stock_movements` row. `pinVerified == true` is required for negative-stock overrides and zero-outs.

## Backup contract

`BackupRepository` (`data/repository/BackupRepository.kt`):
- `exportSnapshotJson()` / `exportInventoryCsv()` / `importSnapshotJson(String)` / `createLocalBackup(Context)` / `syncCloud()` → `NotConfigured` in v1.
- Every JSON snapshot starts with `schemaVersion` and `appId = "com.mystock.app"`.
- Restore runs inside `database.withTransaction`, inserts parent categories before child categories to satisfy the self-referencing FK, and requires Owner PIN verification in the UI.

## Localization contract

All user-facing strings live in `res/values/strings.xml` (English) and `res/values-hi/strings.xml` (Hindi). Locale is stored in `app_prefs` under key `language` and applied with `AppCompatDelegate.setApplicationLocales(...)`. Adding `values-ta`, `values-ml`, `values-mr`, `values-bn`, `values-gu` requires zero Kotlin changes.

## Python tools

- `tools/validate_schema.py` — checks exported Room schema + backups in `app/src/main/assets/samples/`.
- `tools/generate_starter_catalog.py` — regenerates CSV/JSON starter packs in `app/src/main/assets/catalogs/`.
- `tools/verify_release.py` — checks `applicationId`, `versionCode`, `versionName`, and built APK/AAB.
