#!/usr/bin/env python3
"""Zero-dependency JaCoCo XML coverage summary for multi-module Gradle projects.

Outputs a Markdown summary table (module-level + package-level breakdown) to stdout,
and optionally appends it to $GITHUB_STEP_SUMMARY when --github-summary is passed.
"""

from __future__ import annotations

import argparse
import os
import sys
import xml.etree.ElementTree as ET
from pathlib import Path


def _counter(node: ET.Element, counter_type: str) -> tuple[int, int]:
    for child in node.findall("counter"):
        if child.attrib.get("type") == counter_type:
            covered = int(child.attrib.get("covered", "0"))
            missed = int(child.attrib.get("missed", "0"))
            return covered, covered + missed
    return 0, 0


def _pct(covered: int, total: int) -> str:
    if total <= 0:
        return "—"
    return f"{(covered * 100.0 / total):.1f}%"


def parse_report(xml_path: Path) -> tuple[tuple[int, int], tuple[int, int], list[dict]]:
    tree = ET.parse(xml_path)
    root = tree.getroot()
    line_cov, line_tot = _counter(root, "LINE")
    branch_cov, branch_tot = _counter(root, "BRANCH")

    packages: list[dict] = []
    for pkg in root.findall("package"):
        name = pkg.attrib.get("name", "").replace("/", ".")
        pl_cov, pl_tot = _counter(pkg, "LINE")
        pb_cov, pb_tot = _counter(pkg, "BRANCH")
        if pl_tot > 0:
            packages.append(
                {
                    "name": name,
                    "line_cov": pl_cov,
                    "line_tot": pl_tot,
                    "branch_cov": pb_cov,
                    "branch_tot": pb_tot,
                }
            )
    return (line_cov, line_tot), (branch_cov, branch_tot), packages


def main() -> int:
    parser = argparse.ArgumentParser(description="Summarize JaCoCo XML coverage reports.")
    parser.add_argument(
        "reports",
        nargs="*",
        help="Optional module=path/to/report.xml pairs; auto-discovers */build/reports/coverage/test/debug/report.xml if omitted.",
    )
    parser.add_argument(
        "--github-summary",
        action="store_true",
        help="Append Markdown summary to $GITHUB_STEP_SUMMARY when running in GitHub Actions.",
    )
    args = parser.parse_args()

    root = Path(__file__).resolve().parent.parent
    targets: list[tuple[str, Path]] = []
    if args.reports:
        for spec in args.reports:
            if "=" in spec:
                mod, rel = spec.split("=", 1)
                targets.append((mod, root / rel))
            else:
                p = root / spec
                targets.append((p.parts[0] if p.parts else p.name, p))
    else:
        for xml_file in sorted(root.glob("*/build/reports/coverage/test/debug/report.xml")):
            targets.append((xml_file.relative_to(root).parts[0], xml_file))

    if not targets:
        print("ERROR: No JaCoCo report.xml files found.", file=sys.stderr)
        return 1

    lines: list[str] = [
        "### Unit Test Code Coverage Summary",
        "",
        "| Module | Line Coverage | Lines (Covered / Total) | Branch Coverage | Branches (Covered / Total) |",
        "| :--- | ---: | ---: | ---: | ---: |",
    ]

    tot_l_cov = tot_l_all = tot_b_cov = tot_b_all = 0
    all_packages: list[tuple[str, dict]] = []

    for mod, xml_path in targets:
        if not xml_path.is_file():
            print(f"ERROR: Coverage XML not found: {xml_path}", file=sys.stderr)
            return 1
        (lc, lt), (bc, bt), pkgs = parse_report(xml_path)
        tot_l_cov += lc
        tot_l_all += lt
        tot_b_cov += bc
        tot_b_all += bt
        lines.append(f"| `{mod}` | **{_pct(lc, lt)}** | {lc} / {lt} | {_pct(bc, bt)} | {bc} / {bt} |")
        for pkg in pkgs:
            all_packages.append((mod, pkg))

    lines.append(
        f"| **Total** | **{_pct(tot_l_cov, tot_l_all)}** | {tot_l_cov} / {tot_l_all} | "
        f"{_pct(tot_b_cov, tot_b_all)} | {tot_b_cov} / {tot_b_all} |"
    )

    non_ui_pkgs = [
        (m, p) for m, p in all_packages if ".ui." not in f".{p['name']}." and not p["name"].endswith(".ui")
    ]
    if non_ui_pkgs:
        lines.extend(
            [
                "",
                "#### Core / Non-UI Package Breakdown",
                "",
                "| Module | Package | Line Coverage | Lines | Branch Coverage |",
                "| :--- | :--- | ---: | ---: | ---: |",
            ]
        )
        non_ui_pkgs.sort(key=lambda item: (item[1]["line_cov"] / max(1, item[1]["line_tot"]), -item[1]["line_tot"]))
        for mod, p in non_ui_pkgs:
            lines.append(
                f"| `{mod}` | `{p['name']}` | {_pct(p['line_cov'], p['line_tot'])} | "
                f"{p['line_cov']} / {p['line_tot']} | {_pct(p['branch_cov'], p['branch_tot'])} |"
            )

    markdown = "\n".join(lines) + "\n"
    print(markdown)

    if args.github_summary:
        summary_path = os.environ.get("GITHUB_STEP_SUMMARY")
        if summary_path:
            with open(summary_path, "a", encoding="utf-8") as fh:
                fh.write("\n" + markdown)

    return 0


if __name__ == "__main__":
    sys.exit(main())
