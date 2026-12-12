#!/usr/bin/env python3
"""
Qingzhou (轻舟) Real-Device ADB + UIAutomator E2E Regression Suite.

Usage:
    python scripts/e2e_regression.py
    python scripts/e2e_regression.py --adb /path/to/adb
"""

import argparse
import re
import subprocess
import sys
import time


PACKAGE = "com.smbbrowser.app"
ACTIVITY = "com.smbbrowser.app/.MainActivity"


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

    def find_bounds(self, xml: str, pattern: str):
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


def run_suite(runner: DeviceRunner) -> int:
    results = []

    def record(name: str, ok: bool, detail: str = "") -> None:
        results.append((name, ok, detail))
        status = "PASS" if ok else "FAIL"
        print(f"[{status}] {name}" + (f" — {detail}" if detail else ""))

    # Fresh launch
    runner.adb("logcat", "-c")
    runner.adb("shell", "am", "force-stop", PACKAGE)
    runner.adb("shell", "am", "start", "-n", ACTIVITY)
    time.sleep(1.5)

    # TC1: Cold start Home verification
    xml = runner.dump_xml()
    tc1 = ("轻舟" in xml) and ("图片" in xml) and ("首页" in xml) and ("设备" in xml) and ("设置" in xml)
    record("TC1 Cold start & Home chrome", tc1)

    # TC2: Home Search 5x repeated stress test (ensures zero tab drift to Devices)
    search_pt = runner.find_bounds(xml, r'content-desc="搜索文件"')
    tc2_ok = search_pt is not None
    if search_pt:
        for i in range(5):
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
                runner.adb("shell", "input", "keyevent", "4")
                time.sleep(0.45)
    record("TC2 Home Search 5x zero-drift stress", tc2_ok)

    # TC3: Dock 3-tab glide (Home -> Devices -> Settings -> Home)
    xml = runner.dump_xml()
    dev_pt = runner.find_bounds(xml, r'text="设备"')
    set_pt = runner.find_bounds(xml, r'text="设置"')
    home_pt = runner.find_bounds(xml, r'text="首页"')
    tc3_ok = False
    if dev_pt and set_pt and home_pt:
        runner.tap(dev_pt[0], dev_pt[1], wait=0.55)
        dxml = runner.dump_xml()
        runner.tap(set_pt[0], set_pt[1], wait=0.55)
        sxml = runner.dump_xml()
        runner.tap(home_pt[0], home_pt[1], wait=0.55)
        tc3_ok = ("设备" in dxml) and ("外观与动效" in sxml)
    record("TC3 Dock 3-tab GPU glide", tc3_ok)

    # TC4: Settings -> About -> Replay Onboarding -> Skip -> Settings lands on ROOT
    tc4_ok = False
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
                tc4_ok = has_cover and skipped and back_to_root
    record("TC4 Onboarding 4-slide cover & Settings root reset", tc4_ok)

    # Return cleanly to Home
    if home_pt:
        runner.tap(home_pt[0], home_pt[1], wait=0.4)

    # TC5: Crash log check
    crash_log = runner.adb("logcat", "-d", "-b", "crash")
    tc5_ok = "FATAL EXCEPTION" not in crash_log
    record("TC5 Zero runtime crashes (logcat -b crash)", tc5_ok)

    passed = sum(1 for _, ok, _ in results if ok)
    total = len(results)
    print(f"\nE2E SUMMARY: {passed}/{total} PASSED")
    return 0 if passed == total else 1


def main() -> int:
    parser = argparse.ArgumentParser(description="Qingzhou ADB E2E Regression Suite")
    parser.add_argument("--adb", default="adb", help="Path to adb executable")
    args = parser.parse_args()
    runner = DeviceRunner(args.adb)
    return run_suite(runner)


if __name__ == "__main__":
    sys.exit(main())
