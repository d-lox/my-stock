#!/usr/bin/env python3
"""Verify MyStock Gradle metadata and the produced APK artifact."""
from __future__ import annotations

import argparse
import re
import sys
import zipfile
from pathlib import Path


def read_gradle(path: Path) -> str:
    return path.read_text(encoding="utf-8")


def main() -> int:
    parser = argparse.ArgumentParser(description="Verify MyStock release build outputs")
    parser.add_argument("--apk", default="app/build/outputs/apk/release/app-release.apk")
    parser.add_argument("--aab", default="")
    parser.add_argument("--version-code", type=int, default=None)
    parser.add_argument("--version-name", default="1.0.0")
    parser.add_argument("--application-id", default="com.mystock.app")
    args = parser.parse_args()

    root = Path(__file__).resolve().parent.parent
    gradle = root / "app/build.gradle.kts"
    if not gradle.exists():
        print(f"ERROR: missing {gradle}")
        return 1
    content = read_gradle(gradle)
    errors: list[str] = []

    if f'applicationId = "{args.application_id}"' not in content:
        errors.append(f"applicationId {args.application_id!r} not found in app/build.gradle.kts")
    if f'versionName = "{args.version_name}"' not in content:
        errors.append(f"versionName {args.version_name!r} not found in app/build.gradle.kts")
    match = re.search(r'versionCode\s*=\s*versionCodeProperty\.toIntOrNull\(\)\s*\?:\s*(\d+)', content)
    default_code = int(match.group(1)) if match else None
    if default_code is None:
        errors.append("versionCode fallback not found in app/build.gradle.kts")
    elif args.version_code is not None and args.version_code < default_code:
        errors.append(f"versionCode {args.version_code} is lower than default {default_code}")

    apk = Path(args.apk)
    if not apk.is_absolute():
        apk = root / apk
    if not apk.exists() or apk.stat().st_size < 10_000:
        errors.append(f"APK missing or too small: {apk}")
    else:
        with zipfile.ZipFile(apk) as archive:
            names = set(archive.namelist())
            if "AndroidManifest.xml" not in names:
                errors.append(f"APK has no AndroidManifest.xml: {apk}")
            if not any(name.startswith("classes") and name.endswith(".dex") for name in names):
                errors.append(f"APK has no DEX files: {apk}")

    if args.aab:
        aab = Path(args.aab)
        if not aab.is_absolute():
            aab = root / aab
        if not aab.exists() or aab.stat().st_size < 10_000:
            errors.append(f"AAB missing or too small: {aab}")

    if errors:
        for error in errors:
            print(f"ERROR: {error}")
        return 1
    size_mb = apk.stat().st_size / (1024 * 1024)
    print(f"OK: {args.application_id} v{args.version_name} ({args.version_code or default_code}) • APK {size_mb:.1f} MB")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
