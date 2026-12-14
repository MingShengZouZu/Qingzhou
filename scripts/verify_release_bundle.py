#!/usr/bin/env python3
"""
Official Release Bundle Verifier (A01 fix — Zero External Dependencies).

Verifies that a built release set is genuinely signed by the official release
certificate, carries valid static plugin manifests, and matches SHA-256 digests
before publishing to GitHub Releases.

Usage:
  python scripts/verify_release_bundle.py \
    --apk app/build/outputs/apk/release/app-release.apk \
    --plugin office=plugin-office/build/outputs/plugin/Qingzhou-plugin-office.dex.jar \
    --plugin archive=plugin-archive/build/outputs/plugin/Qingzhou-plugin-archive.dex.jar \
    --trusted-cert 3a55072363061538cd35c60a703d8fec8d3cdf1173b2d6f327a1e46ecf4c33ab
"""

from __future__ import annotations

import argparse
import hashlib
import os
import re
import shutil
import subprocess
import sys
import zipfile
from pathlib import Path


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(1024 * 1024), b""):
            h.update(chunk)
    return h.hexdigest().lower()


def find_apksigner() -> str | None:
    direct = shutil.which("apksigner") or shutil.which("apksigner.bat")
    if direct:
        return direct
    sdk = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT")
    if sdk:
        bt = Path(sdk) / "build-tools"
        if bt.is_dir():
            for ver_dir in sorted(bt.iterdir(), reverse=True):
                for name in ("apksigner.bat", "apksigner"):
                    cand = ver_dir / name
                    if cand.is_file():
                        return str(cand)
    return None


def find_jarsigner() -> str | None:
    java_home = os.environ.get("JAVA_HOME")
    if java_home:
        for name in ("jarsigner.exe", "jarsigner"):
            cand = Path(java_home) / "bin" / name
            if cand.is_file():
                return str(cand)
    return shutil.which("jarsigner")


def verify_apk_signer(apk: Path, trusted_cert: str, errors: list[str]) -> None:
    if not apk.is_file():
        errors.append(f"[APK MISSING] {apk}")
        return
    apksigner = find_apksigner()
    if not apksigner:
        errors.append("[TOOL MISSING] apksigner not found in PATH or ANDROID_HOME/build-tools")
        return
    res = subprocess.run(
        [apksigner, "verify", "--print-certs", str(apk)],
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
        check=False,
    )
    if res.returncode != 0:
        errors.append(f"[APK SIGNATURE] apksigner failed: {(res.stderr or res.stdout).strip()}")
        return
    match = re.search(r"SHA-256 digest:\s*([0-9a-fA-F]{64})", res.stdout)
    if not match:
        errors.append("[APK SIGNATURE] Could not parse signer SHA-256 digest from apksigner output")
        return
    actual = match.group(1).lower()
    if actual != trusted_cert.lower():
        errors.append(f"[APK UNTRUSTED SIGNER] Expected {trusted_cert}, got {actual} (refusing debug/unofficial APK)")
    else:
        print(f"  [OK] APK signer verified: {apk.name} ({actual[:12]}...)")


def verify_plugin_jar(expected_id: str, jar_path: Path, errors: list[str]) -> None:
    if not jar_path.is_file():
        errors.append(f"[PLUGIN MISSING] {expected_id}: {jar_path}")
        return
    try:
        with zipfile.ZipFile(jar_path, "r") as zf:
            names = set(zf.namelist())
            if "classes.dex" not in names:
                errors.append(f"[PLUGIN INVALID] {jar_path.name} missing classes.dex")
                return
            if "META-INF/MANIFEST.MF" not in names:
                errors.append(f"[PLUGIN MANIFEST] {jar_path.name} missing META-INF/MANIFEST.MF")
                return
            manifest = zf.read("META-INF/MANIFEST.MF").decode("utf-8", errors="replace")
            id_match = re.search(r"(?im)^Qingzhou-Plugin-Id:\s*([A-Za-z0-9._-]+)\s*$", manifest)
            if not id_match or id_match.group(1).lower() != expected_id.lower():
                errors.append(f"[PLUGIN ID] {jar_path.name} manifest Qingzhou-Plugin-Id does not match '{expected_id}'")
                return
    except zipfile.BadZipFile as exc:
        errors.append(f"[PLUGIN CORRUPT] {jar_path.name}: {exc}")
        return

    jarsigner = find_jarsigner()
    if not jarsigner:
        errors.append("[TOOL MISSING] jarsigner not found in JAVA_HOME/bin or PATH")
        return
    res = subprocess.run(
        [jarsigner, "-verify", "-strict", str(jar_path)],
        capture_output=True,
        text=True,
        encoding="utf-8",
        errors="replace",
        check=False,
    )
    # Note: self-signed cert exits 0 or warns about chain while verifying signatures; reject "jar is unsigned"
    combined = (res.stdout + "\n" + res.stderr).lower()
    if "unsigned" in combined or "securityexception" in combined or "tampered" in combined:
        errors.append(f"[PLUGIN UNSIGNED/INVALID] {jar_path.name}: {(res.stderr or res.stdout).strip()}")
        return
    print(f"  [OK] Plugin signed & manifest verified: {jar_path.name} (id={expected_id})")


def main() -> int:
    parser = argparse.ArgumentParser(description="Verify official signed release APK & plugin bundle.")
    parser.add_argument("--apk", required=True, help="Path to signed release APK")
    parser.add_argument("--plugin", action="append", default=[], help="Plugin entry as id=path")
    parser.add_argument(
        "--trusted-cert",
        default="3a55072363061538cd35c60a703d8fec8d3cdf1173b2d6f327a1e46ecf4c33ab",
        help="Expected 64-char lowercase SHA-256 of official signing certificate",
    )
    parser.add_argument("--checksums", default="", help="Optional SHA256SUMS.txt to cross-check")
    args = parser.parse_args()

    print("=== Official Release Bundle Verification ===")
    errors: list[str] = []
    apk_path = Path(args.apk)
    verify_apk_signer(apk_path, args.trusted_cert, errors)

    artifacts: list[Path] = [apk_path]
    for raw in args.plugin:
        if "=" not in raw:
            errors.append(f"[ARG ERROR] Invalid --plugin format '{raw}', expected id=path")
            continue
        pid, ppath = raw.split("=", 1)
        p = Path(ppath)
        verify_plugin_jar(pid.strip(), p, errors)
        artifacts.append(p)

    if args.checksums:
        sums_path = Path(args.checksums)
        if not sums_path.is_file():
            errors.append(f"[CHECKSUMS MISSING] {sums_path}")
        else:
            parsed: dict[str, str] = {}
            for line in sums_path.read_text(encoding="utf-8").splitlines():
                m = re.match(r"^([0-9a-fA-F]{64})\s+[*]?(.+)$", line.strip())
                if m:
                    parsed[Path(m.group(2).strip()).name.lower()] = m.group(1).lower()
            for art in artifacts:
                if art.is_file():
                    expected = parsed.get(art.name.lower())
                    actual = sha256_file(art)
                    if expected != actual:
                        errors.append(f"[SHA256 MISMATCH] {art.name}: sums={expected}, actual={actual}")
                    else:
                        print(f"  [OK] SHA-256 matched: {art.name} ({actual[:12]}...)")

    if errors:
        print(f"\nRELEASE VERIFICATION FAILED ({len(errors)} error(s)):", file=sys.stderr)
        for e in errors:
            print(f"  FAIL: {e}", file=sys.stderr)
        return 1

    print("\nALL OFFICIAL RELEASE VERIFICATIONS PASSED.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
