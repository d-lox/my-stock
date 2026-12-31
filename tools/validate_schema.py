#!/usr/bin/env python3
"""Validate exported Room schema JSON and MyStock backup JSON snapshots."""
from __future__ import annotations

import json
import sys
from pathlib import Path

EXPECTED_TABLES = {
    "businesses", "locations", "categories", "products", "stock_balances",
    "stock_movements", "money_entries", "due_parties", "shop_profile",
    "feature_interest", "app_prefs",
}

EXPECTED_COLUMNS = {
    "businesses": {"id", "name", "shopType", "customShopTypeLabel", "iconKey", "ownerPhone", "ownerPinHash", "createdAt", "updatedAt"},
    "locations": {"id", "businessId", "name", "type", "sortOrder", "isActive"},
    "categories": {"id", "businessId", "name", "parentId", "sortOrder"},
    "products": {"id", "businessId", "categoryId", "sku", "barcode", "qrPayload", "name", "photoUri",
                 "baseUnit", "bundleUnitName", "bundleMultiplier", "minStockAlert", "deadStockDays",
                 "isStarterItem", "isActive", "updatedAt"},
    "stock_balances": {"id", "productId", "locationId", "sealedBundles", "looseUnits", "rolledState", "updatedAt"},
    "stock_movements": {"id", "businessId", "productId", "fromLocationId", "toLocationId", "movementType",
                        "deltaBundles", "deltaUnits", "actorLabel", "note", "pinVerified", "createdAt"},
    "money_entries": {"id", "businessId", "channel", "direction", "amountPaise", "note", "entryDate", "createdAt"},
    "due_parties": {"id", "businessId", "name", "phone", "direction", "balancePaise", "updatedAt"},
    "shop_profile": {"businessId", "displayName", "tagline", "phone", "email", "address", "logoUri", "updatedAt"},
    "feature_interest": {"featureKey", "interested", "tapCount", "updatedAt"},
    "app_prefs": {"key", "value"},
}

BACKUP_KEYS = {
    "schemaVersion", "appId", "exportedAt", "businesses", "locations", "categories",
    "products", "stockBalances", "stockMovements", "moneyEntries", "dueParties",
    "shopProfiles", "featureInterests", "appPrefs",
}


def validate_room_schema(path: Path) -> list[str]:
    errors: list[str] = []
    try:
        data = json.loads(path.read_text(encoding="utf-8"))
    except Exception as exc:
        return [f"{path}: invalid JSON ({exc})"]

    db = data.get("database", {})
    if db.get("version") != 1:
        errors.append(f"{path}: expected database version 1, got {db.get('version')}")
    tables = {t.get("tableName"): t for t in db.get("entities", [])}
    missing_tables = EXPECTED_TABLES - set(tables)
    if missing_tables:
        errors.append(f"{path}: missing tables: {sorted(missing_tables)}")
    for name, entity in tables.items():
        if name not in EXPECTED_COLUMNS:
            continue
        columns = {c.get("columnName") or c.get("fieldPath") or c.get("name") for c in entity.get("fields", [])}
        missing_cols = EXPECTED_COLUMNS[name] - columns
        if missing_cols:
            errors.append(f"{path}: table {name} missing columns: {sorted(missing_cols)}")
    balances = tables.get("stock_balances", {})
    unique_indices = [
        idx for idx in balances.get("indices", [])
        if idx.get("unique") and set(idx.get("columnNames", [])) == {"productId", "locationId", "rolledState"}
    ]
    if not unique_indices:
        errors.append(f"{path}: stock_balances missing unique index on (productId, locationId, rolledState)")
    return errors


def validate_backup(path: Path) -> list[str]:
    try:
        data = json.loads(path.read_text(encoding="utf-8"))
    except Exception as exc:
        return [f"{path}: invalid JSON ({exc})"]
    errors = []
    missing = BACKUP_KEYS - set(data)
    if missing:
        errors.append(f"{path}: missing backup keys: {sorted(missing)}")
    if data.get("appId") != "com.mystock.app":
        errors.append(f"{path}: invalid appId {data.get('appId')!r}")
    if not isinstance(data.get("schemaVersion"), int) or data["schemaVersion"] < 1:
        errors.append(f"{path}: invalid schemaVersion")
    for key in ("businesses", "locations", "products", "stockBalances", "stockMovements"):
        if not isinstance(data.get(key), list):
            errors.append(f"{path}: {key} must be a list")
    return errors


def main() -> int:
    root = Path(__file__).resolve().parent.parent
    schema = root / "app/schemas/com.mystock.app.data.db.MyStockDatabase/1.json"
    errors: list[str] = []
    if schema.exists():
        errors += validate_room_schema(schema)
    else:
        print(f"INFO: Room schema not exported yet: {schema}")

    backups = sorted((root / "app/src/main/assets/samples").glob("*.json")) if (
        root / "app/src/main/assets/samples"
    ).exists() else []
    for path in backups:
        errors += validate_backup(path)
    for arg in sys.argv[1:]:
        path = Path(arg)
        if not path.exists():
            errors.append(f"{path}: file not found")
        elif "schema" in path.name.lower():
            errors += validate_room_schema(path)
        else:
            errors += validate_backup(path)

    if errors:
        for error in errors:
            print(f"ERROR: {error}")
        return 1
    print(f"OK: Room schema + {len(backups)} sample backup(s) validated")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
