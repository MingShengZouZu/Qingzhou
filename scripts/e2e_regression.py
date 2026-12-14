#!/usr/bin/env python3
"""
Qingzhou (轻舟) Real-Device ADB + UIAutomator E2E Regression & Performance Baseline Suite.

Usage:
    python scripts/e2e_regression.py
    python scripts/e2e_regression.py --adb /path/to/adb --report-json build/e2e-report.json
"""

from __future__ import annotations

import argparse
import json
import os
import re
import shutil
import subprocess
import sys
import time
from datetime import datetime, timezone
from pathlib import Path


PACKAGE = "com.smbbrowser.app"
ACTIVITY = "com.smbbrowser.app/.MainActivity"


def resolve_adb(explicit: str | None) -> str:
    if explicit and explicit != "adb":
        return explicit
    found = shutil.which("adb")
    if found:
        return found

    root = Path(__file__).resolve().parent.parent
    local_props = root / "local.properties"
    if local_props.is_file():
        for line in local_props.read_text(encoding="utf-8", errors="ignore").splitlines():
            if line.startswith("sdk.dir="):
                raw = line.split("=", 1)[1].strip()
                sdk_dir = raw.replace("\\\\", "\\").replace("\\:", ":")
                exe = Path(sdk_dir) / "platform-tools" / ("adb.exe" if os.name == "nt" else "adb")
                if exe.is_file():
                    return str(exe)

    for env_key in ("ANDROID_HOME", "ANDROID_SDK_ROOT"):
        sdk_env = os.environ.get(env_key)
        if sdk_env:
            exe = Path(sdk_env) / "platform-tools" / ("adb.exe" if os.name == "nt" else "adb")
            if exe.is_file():
                return str(exe)
    return "adb"


class DeviceRunner:
    def __init__(self, adb_path: str):
        self.adb_path = adb_path

    def adb(self, *args: str) -> str:
        return subprocess.check_output(
            [self.adb_path, *args], stderr=subprocess.STDOUT
        ).decode("utf-8", errors="ignore")

    def dump_xml(self) -> str:
        self.adb("shell", "uiautomator", "dump", "/sdcard/qz_ui.xml")
        return self.adb("shell", "cat", "/sdcard/qz_ui.xml")

    def find_bounds(self, xml: str, pattern: str) -> tuple[int, int] | None:
        m = re.search(pattern + r'[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml)
        if not m:
            return None
        x1, y1, x2, y2 = map(int, m.groups())
        return (x1 + x2) // 2, (y1 + y2) // 2

    def tap_match(self, pattern: str, wait: float = 0.55) -> bool:
        xml = self.dump_xml()
        pt = self.find_bounds(xml, pattern)
        if not pt:
            return False
        self.adb("shell", "input", "tap", str(pt[0]), str(pt[1]))
        time.sleep(wait)
        return True

    def tap(self, x: int, y: int, wait: float = 0.5) -> None:
        self.adb("shell", "input", "tap", str(x), str(y))
        time.sleep(wait)

    def press_back(self, wait: float = 0.45) -> None:
        self.adb("shell", "input", "keyevent", "4")
        time.sleep(wait)

    def get_installed_version(self) -> str:
        out = self.adb("shell", "dumpsys", "package", PACKAGE)
        m = re.search(r"versionName=([^\s]+)", out)
        return m.group(1) if m else "unknown"

    def parse_gfxinfo(self) -> dict[str, float | int | None]:
        out = self.adb("shell", "dumpsys", "gfxinfo", PACKAGE)
        total = _match_int(out, r"Total frames rendered:\s*(\d+)")
        janky = _match_int(out, r"Janky frames:\s*(\d+)")
        jank_pct = _match_float(out, r"Janky frames:\s*\d+\s*\(([\d.]+)%\)")
        p50 = _match_int(out, r"50th percentile:\s*(\d+)ms")
        p90 = _match_int(out, r"90th percentile:\s*(\d+)ms")
        p95 = _match_int(out, r"95th percentile:\s*(\d+)ms")
        p99 = _match_int(out, r"99th percentile:\s*(\d+)ms")
        if jank_pct is None and total and total > 0 and janky is not None:
            jank_pct = round(janky * 100.0 / total, 2)
        return {
            "totalFrames": total,
            "jankyFrames": janky,
            "jankPercent": jank_pct,
            "p50Ms": p50,
            "p90Ms": p90,
            "p95Ms": p95,
            "p99Ms": p99,
        }


def _match_int(text: str, pattern: str) -> int | None:
    m = re.search(pattern, text)
    return int(m.group(1)) if m else None


def _match_float(text: str, pattern: str) -> float | None:
    m = re.search(pattern, text)
    return float(m.group(1)) if m else None


def run_suite(
    runner: DeviceRunner,
    max_cold_start_ms: int,
    max_jank_pct: float,
    report_json: str | None,
) -> int:
    results: list[dict] = []

    def record(name: str, ok: bool, detail: str = "") -> None:
        results.append({"name": name, "passed": ok, "detail": detail})
        status = "PASS" if ok else "FAIL"
        print(f"[{status}] {name}" + (f" — {detail}" if detail else ""))

    app_version = runner.get_installed_version()
    print(f"=== Qingzhou Real-Device E2E & Perf Baseline (v{app_version}) ===")

    # Fresh cold launch with am start -W -S for exact TotalTime measurement
    runner.adb("logcat", "-c")
    runner.adb("shell", "am", "force-stop", PACKAGE)
    time.sleep(0.4)
    start_out = runner.adb("shell", "am", "start", "-W", "-S", "-n", ACTIVITY)
    total_time_ms = _match_int(start_out, r"TotalTime:\s*(\d+)")
    wait_time_ms = _match_int(start_out, r"WaitTime:\s*(\d+)")
    time.sleep(1.2)

    # TC1: Cold start Home chrome + startup budget
    xml = runner.dump_xml()
    has_home_chrome = ("轻舟" in xml) and ("图片" in xml) and ("首页" in xml) and ("设备" in xml) and ("设置" in xml)
    cold_ok = (total_time_ms is not None) and (total_time_ms <= max_cold_start_ms)
    record(
        "TC1 Cold start latency & Home chrome",
        has_home_chrome and cold_ok,
        f"TotalTime={total_time_ms}ms (budget <= {max_cold_start_ms}ms), WaitTime={wait_time_ms}ms",
    )

    # Reset gfxinfo counters right before interactive UI tour
    runner.adb("shell", "dumpsys", "gfxinfo", PACKAGE, "reset")

    # TC2: Home Search 5x repeated stress test (ensures zero tab drift to Devices)
    search_pt = runner.find_bounds(xml, r'content-desc="搜索文件"')
    tc2_ok = search_pt is not None
    if search_pt:
        for _ in range(5):
            runner.tap(search_pt[0], search_pt[1], wait=0.65)
            sxml = runner.dump_xml()
            has_cancel = 'text="取消"' in sxml
            has_home = ('text="图片"' in sxml) or ('text="视频"' in sxml)
            if not (has_cancel and has_home):
                tc2_ok = False
                break
            cancel_pt = runner.find_bounds(sxml, r'text="取消"')
            if cancel_pt:
                runner.tap(cancel_pt[0], cancel_pt[1], wait=0.45)
            else:
                runner.press_back(wait=0.45)
    record("TC2 Home Search 5x zero-drift stress", tc2_ok)

    # TC3: Home Category Drawer open & dismiss
    tc3_ok = False
    if runner.tap_match(r'text="文档"', wait=0.65):
        cxml = runner.dump_xml()
        sheet_opened = ("去设备" in cxml) or ("暂无" in cxml) or ("共 " in cxml)
        runner.press_back(wait=0.55)
        after_xml = runner.dump_xml()
        back_home = ("轻舟" in after_xml) and ("首页" in after_xml)
        tc3_ok = sheet_opened and back_home
    record("TC3 Home Category Drawer open & dismiss", tc3_ok)

    # TC4: Dock 3-tab glide (Home -> Devices -> Settings -> Home)
    xml = runner.dump_xml()
    dev_pt = runner.find_bounds(xml, r'text="设备"')
    set_pt = runner.find_bounds(xml, r'text="设置"')
    home_pt = runner.find_bounds(xml, r'text="首页"')
    tc4_ok = False
    if dev_pt and set_pt and home_pt:
        runner.tap(dev_pt[0], dev_pt[1], wait=0.55)
        dxml = runner.dump_xml()
        runner.tap(set_pt[0], set_pt[1], wait=0.55)
        sxml = runner.dump_xml()
        runner.tap(home_pt[0], home_pt[1], wait=0.55)
        tc4_ok = ("设备" in dxml) and ("外观与动效" in sxml)
    record("TC4 Dock 3-tab GPU glide", tc4_ok)

    # TC5: Settings -> Plugin Center navigation & clean back
    tc5_ok = False
    if set_pt:
        runner.tap(set_pt[0], set_pt[1], wait=0.55)
        if runner.tap_match(r'text="插件中心"', wait=0.65):
            pxml = runner.dump_xml()
            has_plugins = ("Office" in pxml) and ("压缩" in pxml)
            runner.press_back(wait=0.55)
            back_xml = runner.dump_xml()
            tc5_ok = has_plugins and ("外观与动效" in back_xml)
    record("TC5 Settings -> Plugin Center & back", tc5_ok)

    # TC6: Settings -> About -> Replay Onboarding -> Skip -> Settings lands on ROOT
    tc6_ok = False
    if set_pt:
        runner.tap(set_pt[0], set_pt[1], wait=0.55)
        if runner.tap_match(r'text="关于 轻舟"', wait=0.6):
            if runner.tap_match(r'text="重新查看欢迎引导"', wait=0.8):
                oxml = runner.dump_xml()
                has_cover = ("1 / 4" in oxml) and ("东方玉瓷" in oxml)
                skipped = runner.tap_match(r'text="跳过"', wait=0.6)
                runner.tap(set_pt[0], set_pt[1], wait=0.6)
                rxml = runner.dump_xml()
                back_to_root = ("外观与动效" in rxml) and ("重新查看欢迎引导" not in rxml)
                tc6_ok = has_cover and skipped and back_to_root
    record("TC6 Onboarding 4-slide cover & Settings root reset", tc6_ok)

    # Return cleanly to Home
    if home_pt:
        runner.tap(home_pt[0], home_pt[1], wait=0.4)

    # TC7: Frame rendering / jank baseline via dumpsys gfxinfo
    gfx = runner.parse_gfxinfo()
    jank_pct = gfx["jankPercent"]
    total_frames = gfx["totalFrames"]
    tc7_ok = (total_frames is not None and total_frames > 0) and (
        jank_pct is not None and jank_pct <= max_jank_pct
    )
    record(
        "TC7 Frame rendering & jank baseline (gfxinfo)",
        tc7_ok,
        f"frames={total_frames}, janky={gfx['jankyFrames']} ({jank_pct}%, budget <= {max_jank_pct}%), "
        f"P50={gfx['p50Ms']}ms P90={gfx['p90Ms']}ms P95={gfx['p95Ms']}ms P99={gfx['p99Ms']}ms",
    )

    # TC8: Crash log check
    crash_log = runner.adb("logcat", "-d", "-b", "crash")
    tc8_ok = "FATAL EXCEPTION" not in crash_log
    record("TC8 Zero runtime crashes (logcat -b crash)", tc8_ok)

    passed = sum(1 for item in results if item["passed"])
    total = len(results)
    print(f"\nE2E SUMMARY: {passed}/{total} PASSED")

    if report_json:
        out_path = Path(report_json)
        out_path.parent.mkdir(parents=True, exist_ok=True)
        payload = {
            "timestampUtc": datetime.now(timezone.utc).isoformat(),
            "appVersion": app_version,
            "coldStartTotalTimeMs": total_time_ms,
            "coldStartWaitTimeMs": wait_time_ms,
            "gfxinfo": gfx,
            "passed": passed,
            "total": total,
            "cases": results,
        }
        out_path.write_text(json.dumps(payload, indent=2, ensure_ascii=False), encoding="utf-8")
        print(f"Wrote E2E baseline report: {out_path}")

    return 0 if passed == total else 1


def main() -> int:
    parser = argparse.ArgumentParser(description="Qingzhou ADB E2E Regression & Performance Baseline Suite")
    parser.add_argument("--adb", default="adb", help="Path to adb executable (auto-resolved if omitted)")
    parser.add_argument("--max-cold-start-ms", type=int, default=2500, help="Cold start TotalTime budget in ms")
    parser.add_argument("--max-jank-pct", type=float, default=15.0, help="Max allowed janky frame percentage")
    parser.add_argument("--report-json", default=None, help="Optional output path for structured JSON baseline")
    args = parser.parse_args()

    adb_bin = resolve_adb(args.adb)
    runner = DeviceRunner(adb_bin)
    return run_suite(
        runner=runner,
        max_cold_start_ms=args.max_cold_start_ms,
        max_jank_pct=args.max_jank_pct,
        report_json=args.report_json,
    )


if __name__ == "__main__":
    sys.exit(main())
